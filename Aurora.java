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
    private android.animation.ValueAnimator orbit;
    private float phase;
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        orbit=android.animation.ValueAnimator.ofFloat(0f,(float)(Math.PI*2));
        orbit.setDuration(9200);orbit.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        orbit.setInterpolator(new android.view.animation.LinearInterpolator());
        orbit.addUpdateListener(a->{phase=(float)a.getAnimatedValue();invalidate();});orbit.start();
    }
    protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(orbit!=null){if(visibility==VISIBLE)orbit.resume();else orbit.pause();}
    }
    protected void onDetachedFromWindow(){if(orbit!=null){orbit.cancel();orbit=null;}super.onDetachedFromWindow();}
    protected void onDraw(Canvas c){
        float scale=getHeight()/180f;c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
        pen.setStyle(Paint.Style.FILL);pen.setShader(glow);c.drawCircle(0,0,96,pen);
        pen.setShader(ink);float breath=(float)Math.sin(phase);
        c.save();c.scale(1+.07f*breath,1+.07f*breath);c.rotate(8*breath);c.drawPath(star,pen);c.restore();
        c.rotate(-28+14*breath);pen.setStyle(Paint.Style.STROKE);
        for(int i=0;i<8;i++){pen.setStrokeWidth(1.9f-i*.14f);pen.setAlpha(230-i*23);c.drawPath(ribbon,pen);c.rotate(5);}
        pen.setAlpha(255);pen.setStyle(Paint.Style.FILL);c.drawCircle(47,-44,4,pen);c.drawCircle(-45,43,2.8f,pen);
        c.rotate(-20);c.drawCircle((float)Math.cos(phase)*62,(float)Math.sin(phase)*21,4.2f,pen);
    }
}
