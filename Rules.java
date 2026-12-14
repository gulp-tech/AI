package tech.gulp.coder;
import java.util.Locale;
import java.util.regex.*;

final class Rules {
    static final String ID="Я NovaAI.";
    static boolean identity(String q){
        String s=q.toLowerCase(Locale.ROOT).trim().replaceAll("[?!.]+$","").replaceAll("\\s+"," ");
        if(s.matches(".*(напиши|сделай|создай|исправь|сгенерируй|сравни|объясни|напечатай|переведи).*"))return false;
        if(IntentWeights.identity(s)||s.matches(".*(представься|твоя модель|тво[её] имя|ты за ии|какая ты нейросеть|как тебя зовут|ты за модель|назови свою модель).*"))return true;
        return s.matches("(привет[, ]+)?(а )?(ты кто|кто ты( такой| такая)?|как тебя зовут|кто тебя создал|какая (именно )?(ты |у тебя |твоя )?(нейросеть|модель)( у тебя)?|что ты за (модель|нейросеть)|на какой модели ты( работаешь)?|ты (chatgpt|gpt[- ]?4|novaai)|who are you|what model are you)");
    }
    static boolean app(String q){
        String s=q.toLowerCase(Locale.ROOT);
        if(s.matches("(?s).*(python|пайтон|питон|\\.py\\b).*"))return false;
        return !s.contains("не открывай")&&!s.contains("не запускай")&&s.matches("(?s).*(открой|открыть|запусти|запустить|прямо здесь|прям тут|в чате|предпросмотр|preview|run here).*" )
            &&s.matches("(?s).*(игр[уаы]|приложени|сайт|страниц|html|калькулятор|таймер|game|app|его здесь|её здесь).*" );
    }
    static String html(String text){
        Matcher m=Pattern.compile("(?is)(?:<!doctype\\s+html[^>]*>\\s*)?<html\\b.*?</html\\s*>").matcher(text);
        return m.find()?m.group():null;
    }
}
