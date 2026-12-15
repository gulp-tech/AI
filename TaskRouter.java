package tech.gulp.coder;

import java.io.*;
import java.util.*;

/** Six-class tanh network trained by train_router.py. No permissions or tool calls. */
final class TaskRouter {
    static final String[] TITLES={"Ответ на вопрос","Исправление кода","Создание игры","Разработка для Minecraft","Написание кода","Монтаж видео"};
    static final String[] HINTS={"",
        "For debugging, explain the likely cause, show a minimal fix and one way to verify it. Ask for the error if needed.",
        "For games, include playable controls suited to the device, scoring, restart and collision checks.",
        "For Minecraft, respect the specified edition and version. Do not mix Bukkit and Bedrock APIs. Include required manifest and dependencies.",
        "For coding requests, provide a runnable example, required dependencies and a small test. Never claim tests ran unless verified.",
        "For video editing give a timeline in seconds with shots, cuts, captions and audio cues. Distinguish suggestions from dated trend evidence. Never claim to have watched footage from text snippets."};
    private final Map<String,double[]> inputs=new HashMap<>();
    private final double[][] outputs=new double[TITLES.length][];
    TaskRouter(InputStream stream)throws IOException{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){
            String line;int k=0;
            while((line=in.readLine())!=null){
                String[] cells=line.split("\t");double[] weights=new double[12];
                for(int j=0;j<weights.length;j++)weights[j]=Double.parseDouble(cells[j+1]);
                if(cells[0].equals("#"))outputs[k++]=weights;
                else inputs.put(cells[0],weights);
            }
            if(k!=outputs.length)throw new IOException("Invalid task model");
        }
    }
    int classify(String query){
        Set<String> features=new TreeSet<>();
        for(String word:query.toLowerCase(Locale.ROOT).split("[^а-яёa-z0-9]+")){
            if(word.length()>2)features.add(word);
            for(int i=0;i+4<=word.length();i++)features.add(word.substring(i,i+4));
        }
        double[] h=new double[12];int count=0;
        for(String f:features){
            double[] w=inputs.get(f);if(w==null)continue;
            count++;for(int j=0;j<h.length;j++)h[j]+=w[j];
        }
        if(count==0)return 0;
        for(int j=0;j<h.length;j++)h[j]=Math.tanh(h[j]/Math.sqrt(count));
        double total=0,best=0;int result=0;
        for(int k=0;k<outputs.length;k++){
            double score=0;
            for(int j=0;j<h.length;j++)score+=outputs[k][j]*h[j];
            double value=Math.exp(score);total+=value;
            if(value>best){best=value;result=k;}
        }
        return best/total>=.65?result:0;
    }
}
