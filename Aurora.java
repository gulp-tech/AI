package tech.gulp.coder;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Original vector mark: a luminous ribbon orbiting a four-point star. */
final class Aurora extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ribbon=new Path(),star=new Path();
    private final Shader glow,ink;
    Aurora(Context context,boolean light){
        super(context);
        glow=new RadialGradient(0,0,96,light?0x355d77ff:0x454669e7,0,Shader.TileMode.CLAMP);
        ink=new LinearGradient(-50,30,50,-30,new int[]{0xff8a69ff,0xff4a9cff,0xff41dbc6},null,Shader.TileMode.CLAMP);
        star.moveTo(0,-33);star.cubicTo(4,-9,8,-5,30,0);star.cubicTo(8,5,4,9,0,33);
        star.cubicTo(-4,9,-8,5,-30,0);star.cubicTo(-8,-5,-4,-9,0,-33);star.close();
        ribbon.addOval(new RectF(-62,-21,62,21),Path.Direction.CW);
    }
    protected void onDraw(Canvas c){
        float scale=getHeight()/180f;c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
        pen.setStyle(Paint.Style.FILL);pen.setShader(glow);c.drawCircle(0,0,96,pen);
        pen.setShader(ink);c.drawPath(star,pen);c.rotate(-28);pen.setStyle(Paint.Style.STROKE);
        for(int i=0;i<8;i++){pen.setStrokeWidth(1.9f-i*.14f);pen.setAlpha(230-i*23);c.drawPath(ribbon,pen);c.rotate(5);}
        pen.setAlpha(255);pen.setStyle(Paint.Style.FILL);c.drawCircle(47,-44,4,pen);c.drawCircle(-45,43,2.8f,pen);
    }
}
