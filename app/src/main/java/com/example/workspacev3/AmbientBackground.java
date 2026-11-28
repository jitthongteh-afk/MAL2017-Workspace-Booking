package com.example.workspacev3;
import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
/** Static procedural ambient light, no bitmap or photograph. */
final class AmbientBackground extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    static void apply(Activity a){ViewGroup content=a.findViewById(android.R.id.content);if(content.getChildCount()>0)content.getChildAt(0).setBackground(new AmbientBackground());}
    @Override public void draw(Canvas c){Rect b=getBounds();float w=b.width(),h=b.height();c.save();c.translate(b.left,b.top);c.drawColor(0xFF050507);spot(c,w*.92f,h*.07f,Math.max(w*.56f,h*.22f),0xB0354F9E);spot(c,w*.03f,h*.48f,Math.max(w*.52f,h*.25f),0x98543C8B);spot(c,w*.91f,h*.94f,Math.max(w*.50f,h*.22f),0x88283B68);c.restore();}
    private void spot(Canvas c,float x,float y,float r,int color){if(r<=0)return;paint.setShader(new RadialGradient(x,y,r,new int[]{color,(color&0x00FFFFFF)|0x30000000,color&0x00FFFFFF},new float[]{0,.48f,1},Shader.TileMode.CLAMP));c.drawCircle(x,y,r,paint);paint.setShader(null);}
    @Override public void setAlpha(int alpha){} @Override public void setColorFilter(ColorFilter filter){} @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
