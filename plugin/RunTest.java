public class RunTest {
    public static void main(String[] args){
        StringBuilder got=new StringBuilder();
        assert new nova.NovaCommand().onCommand(got::append,null,"hello",args);
        assert got.toString().equals("Привет");
    }
}
