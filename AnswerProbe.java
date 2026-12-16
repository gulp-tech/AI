package tech.gulp.coder;
import java.io.*;
public class AnswerProbe {
    public static void main(String[] args)throws Exception{
        String q=args[0];int task=new TaskRouter(new FileInputStream("runtime/tasks.tsv")).classify(q);
        String history=args.length>1?Prompt.pair(args[1],args[2],8000):"";
        System.out.print(Prompt.turn("system",Prompt.system(q,task,Rules.app(q)))+history+Prompt.turn("user",q)+"<|im_start|>assistant\n");
    }
}
