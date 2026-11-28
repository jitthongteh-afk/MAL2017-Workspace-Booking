package com.example.workspacev3;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

/** Restrained pointer and press feedback; the ambient texture itself never moves. */
final class GlassMotion {
    private GlassMotion() { }
    static void bind(View view) {
        StateListDrawable outline=new StateListDrawable();
        GradientDrawable highlight=new GradientDrawable();highlight.setColor(0x0AB4D2E8);highlight.setCornerRadius(8*view.getResources().getDisplayMetrics().density);highlight.setStroke(Math.max(1,(int)view.getResources().getDisplayMetrics().density),0x9CB4D2E8);
        outline.addState(new int[]{android.R.attr.state_hovered},highlight);
        outline.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        view.setForeground(outline);
        view.setOnTouchListener((v,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN: scale(v,0.97f,90);break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: scale(v,1f,120);break;
                default: break;
            }
            return false;
        });
        view.setOnHoverListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_HOVER_ENTER){
                scale(v,1.02f,120);v.setTranslationZ(3*v.getResources().getDisplayMetrics().density);
                if(v instanceof TextView)((TextView)v).setShadowLayer(2f,0,0,0x65B4D2E8);
            }else if(event.getActionMasked()==MotionEvent.ACTION_HOVER_EXIT){
                scale(v,1f,120);v.setTranslationZ(0);
                if(v instanceof TextView)((TextView)v).setShadowLayer(0,0,0,Color.TRANSPARENT);
            }
            return false;
        });
    }
    private static void scale(View view,float factor,long duration){
        view.animate().scaleX(factor).scaleY(factor).setDuration(duration).start();
    }
}
