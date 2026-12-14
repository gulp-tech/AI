package tech.gulp.coder;
public class RulesTest {
    public static void main(String[] args){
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
