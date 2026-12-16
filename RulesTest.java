package tech.gulp.coder;
public class RulesTest {
    public static void main(String[] args)throws Exception{
        TaskRouter router=new TaskRouter(new java.io.FileInputStream("runtime/tasks.tsv"));
        assert router.classify("смонтируй видео")==5;
        assert !Prompt.system("Создай APK калькулятор",2,true).contains("restart");
        assert Prompt.system("Создай игру",0,true).contains("restart");
        assert Prompt.review("Задача","Ответ").contains("Задача");
        assert Prompt.pair("вопрос","ответ",300).startsWith("<|im_start|>user");
        assert Prompt.pair("вопрос","Ошибка: сеть",400).isEmpty();
        assert router.classify("привет")==0;
        assert router.classify("почини этот сайт")==1;
        assert router.classify("сделай игру про танки")==2;
        assert router.classify("плагин для paper 1.21")==3;
        assert router.classify("напиши код калькулятора")==4;
        assert Rules.duration(70).equals("< 0,1 с");
        assert Rules.duration(1530).equals("1,5 с");
        assert Rules.duration(65000).equals("1 мин 5 с");
        assert Rules.needsWeb("Проверь в интернете Paper 1.21");
        assert !Rules.needsWeb("напиши пример на Java");
        String longText="START"+new String(new char[9000])+"END";
        assert Rules.context(longText).startsWith("START")&&Rules.context(longText).endsWith("END")&&Rules.context(longText).length()<5500;
        assert Rules.buildLast("Собери APK");
        assert Rules.buildLast("сделай мне .apk");
        assert Rules.app("Создай APK для Android: калькулятор");
        assert !Rules.buildLast("Сделай APK с календарём");
        assert Rules.snake("сделай мне игру в браузере про змейку");
        assert !Rules.snake("Сделай змейку на Python");
        assert Rules.app("создай игру в браузере про кошку");
        assert Rules.reopen("открой прям в браузере");
        assert Rules.reopen("как мне его открыть в браузере ссылка твоя не работает");
        assert !Rules.reopen("открой новую игру");
        assert !Rules.bedrock("setInterval(move, 100)");
        assert Rules.bedrock("import {world} from '@minecraft/server'");
        String page=Rules.bundle("```html\n<html><body><script src='game.js'></script></body></html>\n```\n```css\nbody{}\n```\n```javascript\nstart()\n```");
        assert !page.contains("game.js")&&page.contains("<script>start()")&&page.contains("<style>body{}");
        assert Rules.identity("какая ты модель");
        assert Rules.identity("Какая именно модель?");
        assert !Rules.identity("Какая модель лучше для кода?");
        assert Rules.identity("Скажи пожалуйста как называется твоя модель?");
        assert !Rules.app("Запусти игру на Python");
        assert Rules.app("Создай игру и открой здесь");
        assert !Rules.app("Напиши код игры, не открывай");
        assert Rules.html("```html\n<html>ok</html>```").equals("<html>ok</html>");
        assert Rules.html("<html>unfinished")==null;
    }
}
