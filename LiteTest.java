package tech.gulp.coder;
import java.io.File;
public class LiteTest {
    public static void main(String[] args)throws Exception{
        File model=new File("tests/direct.gguf");
        ProModel loader=new ProModel(model,ProModel.LITE_SIZE,ProModel.LITE_SHA,()->false,s->{});
        loader.download();
        assert model.length()==1117320768L&&!loader.part.exists();
        model.delete();
    }
}
