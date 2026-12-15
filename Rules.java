package tech.gulp.coder;
import java.util.Locale;
import java.util.regex.*;

final class Rules {
    static final String ID="Я NovaAI.";
    static String duration(long ms){
        if(ms<100)return "< 0,1 с";
        if(ms<60000)return (ms/1000)+","+(ms/100%10)+" с";
        return ms/60000+" мин "+(ms/1000%60)+" с";
    }
    static boolean needsWeb(String query){
        return query.toLowerCase(Locale.ROOT).matches("(?s).*(тренды монтажа|популярные стили видеомонтажа|поищи|найди в интернете|проверь в интернете|загугли|проверь в сети|последн[а-я]+ верси[а-я]+|актуальн[а-я]+ верси[а-я]+|search the web|look up online).*" );
    }
    static String context(String text){
        if(text.length()<=5400)return text;
        return text.substring(0,2600)+"\n[… middle omitted …]\n"+text.substring(text.length()-2700);
    }
    static boolean identity(String q){
        String s=q.toLowerCase(Locale.ROOT).trim().replaceAll("[?!.]+$","").replaceAll("\\s+"," ");
        if(s.matches(".*(напиши|сделай|создай|исправь|сгенерируй|сравни|объясни|напечатай|переведи).*"))return false;
        if(IntentWeights.identity(s)||s.matches(".*(представься|твоя модель|тво[её] имя|ты за ии|какая ты нейросеть|как тебя зовут|ты за модель|назови свою модель).*"))return true;
        return s.matches("(привет[, ]+)?(а )?(ты кто|кто ты( такой| такая)?|как тебя зовут|кто тебя создал|какая (именно )?(ты |у тебя |твоя )?(нейросеть|модель)( у тебя)?|что ты за (модель|нейросеть)|на какой модели ты( работаешь)?|ты (chatgpt|gpt[- ]?4|novaai)|who are you|what model are you)");
    }
    static boolean reopen(String query){
        String s=query.toLowerCase(Locale.ROOT).trim();
        return !s.matches("(?s).*(не открывай|не запускай|создай|сделай|напиши|новую|измени|добавь|исправь|python|питон|пайтон|https?://).*")
            &&s.matches("(?s).*(открой|открыть|запусти|запустить|покажи игру|ссылка твоя не работает|open game|open in browser|play again).*")
            &&(s.matches("(?s).*(браузер|игр[уаы]|здесь|тут|окне|экран|её|его|предпросмотр|game|browser|again).*")||s.matches("(запусти|открой)[!. ]*"));
    }
    static boolean snake(String query){
        String s=query.toLowerCase(Locale.ROOT).trim().replaceAll("[!.,?]+$","");
        return s.matches("(пожалуйста )?((сделай|создай|запусти|открой|хочу|давай|сгенерируй) )?(мне )?(игру )?(в браузере )?(про )?(змейк[уа]|snake)( в браузере| на html| для телефона)?( пожалуйста)?")||s.equals("play snake");
    }
    static boolean bedrock(String code){return code.contains("@minecraft/server")||code.contains("@minecraft/vanilla-data");}
    static String bundle(String text){
        String page=html(text);
        Matcher blocks=Pattern.compile("(?i)```(javascript|js|css|html)\\s*\\n([\\s\\S]*?)```").matcher(text);
        StringBuilder scripts=new StringBuilder(),styles=new StringBuilder();
        while(blocks.find()){
            String lang=blocks.group(1).toLowerCase(Locale.ROOT),body=blocks.group(2).trim();
            if(lang.equals("html")){
                if(page==null&&!body.toLowerCase(Locale.ROOT).contains("<html")&&body.startsWith("<"))page="<html><body>"+body+"</body></html>";
            }else if(lang.equals("css"))styles.append("<style>").append(body).append("</style>");
            else if(!bedrock(body))scripts.append("<script>").append(body).append("\n</script>");
        }
        if(page==null)return null;
        if(scripts.length()>0)page=page.replaceAll("(?is)<script\\b[^>]*\\bsrc\\s*=[^>]*>\\s*</script>","");
        if(styles.length()>0)page=page.replaceAll("(?is)<link\\b[^>]*stylesheet[^>]*>","");
        Matcher end=Pattern.compile("(?i)</(?:body|html)\\s*>").matcher(page);
        int i=end.find()?end.start():page.length();
        return page.substring(0,i)+styles+scripts+page.substring(i);
    }
    static boolean buildLast(String q){
        return q.trim().toLowerCase(Locale.ROOT).matches("(собери|сделай|создай|экспортируй|скачай|build|export)( мне)?( это| игру| проект)?( в)? \\.?apk[.! ]*");
    }
    static boolean apk(String q){
        String s=q.toLowerCase(Locale.ROOT);
        return s.matches("(?s).*(apk|апк).*" )&&s.matches("(?s).*(собери|создай|сделай|напиши|build|make|create|разработай).*");
    }
    static boolean app(String q){
        String s=q.toLowerCase(Locale.ROOT);
        if(s.matches("(?s).*(python|пайтон|питон|\\.py\\b).*"))return false;
        if(apk(q))return true;
        if(s.matches("(?s).*(сделай|создай|напиши|разработай|сгенерируй).*")&&s.matches("(?s).*(браузер|html|веб-игр|веб игру).*")&&!s.contains("не открывай"))return true;
        return !s.contains("не открывай")&&!s.contains("не запускай")&&s.matches("(?s).*(открой|открыть|запусти|запустить|прямо здесь|прям тут|в чате|предпросмотр|preview|run here).*" )
            &&s.matches("(?s).*(игр[уаы]|приложени|сайт|страниц|html|калькулятор|таймер|game|app|его здесь|её здесь).*" );
    }
    static String html(String text){
        Matcher m=Pattern.compile("(?is)(?:<!doctype\\s+html[^>]*>\\s*)?<html\\b.*?</html\\s*>").matcher(text);
        return m.find()?m.group():null;
    }
}
