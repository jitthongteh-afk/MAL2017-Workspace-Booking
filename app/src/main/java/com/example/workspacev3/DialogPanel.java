package com.example.workspacev3;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
/** Shared dark overlay: bottom on narrow phones for selection, centered otherwise. */
final class DialogPanel {
    final LinearLayout body;private final Dialog dialog;private final Activity activity;private final boolean bottom;
    DialogPanel(Activity a,String title,boolean selection){activity=a;dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);bottom=selection&&a.getResources().getConfiguration().screenWidthDp<600&&a.getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout panel=new LinearLayout(a);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(18),dp(14),dp(18),dp(14));GradientDrawable bg=new GradientDrawable();bg.setColor(0xFF22242F);bg.setCornerRadius(dp(12));bg.setStroke(dp(1),0xFF494D5B);panel.setBackground(bg);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);TextView t=new TextView(a);t.setText(title);t.setTextColor(0xFFF7F7FA);t.setTextSize(19);t.setTypeface(null,1);head.addView(t,new LinearLayout.LayoutParams(0,dp(48),1));TextView close=new TextView(a);close.setText("×");close.setTextSize(24);close.setTextColor(0xFFB4D2E8);close.setGravity(Gravity.CENTER);close.setContentDescription("Close");close.setOnClickListener(v->dismiss());head.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));panel.addView(head);
        ScrollView scroll=new ScrollView(a){@Override protected void onMeasure(int w,int h){int max=(int)(a.getResources().getDisplayMetrics().heightPixels*.63f);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(max,View.MeasureSpec.AT_MOST));}};body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2));dialog.setContentView(panel);dialog.setCanceledOnTouchOutside(true);
    }
    private int dp(float n){return (int)(n*activity.getResources().getDisplayMetrics().density+.5f);}
    void show(){dialog.show();Window w=dialog.getWindow();if(w==null)return;w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.65f);w.setGravity(bottom?Gravity.BOTTOM:Gravity.CENTER);w.setLayout(bottom?-1:Math.min(activity.getResources().getDisplayMetrics().widthPixels-dp(32),dp(460)),-2);View content=w.getDecorView();content.setAlpha(0f);content.animate().alpha(1f).setDuration(180).start();}
    void dismiss(){dialog.dismiss();}
}
