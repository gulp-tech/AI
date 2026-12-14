package tech.gulp.coder;
public class RulesTest {
    public static void main(String[] args){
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
