package com.appsort.phone;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import android.view.*;
public class HomeGuideActivity extends Activity {
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 void label(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(-1);t.setTextSize(size);t.setPadding(0,dp(8),0,dp(8));l.addView(t);}
 void action(LinearLayout l,String s,Runnable r){TextView t=new TextView(this);t.setText(s);t.setTextColor(-1);t.setTextSize(16);t.setGravity(17);t.setPadding(dp(16),dp(16),dp(16),dp(16));GradientDrawable d=new GradientDrawable();d.setColor(0xff553485);d.setCornerRadius(dp(18));t.setBackground(d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(8));l.addView(t,p);t.setOnClickListener(v->r.run());}
 public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(20),dp(20),dp(20),dp(20));l.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff20132e,0xff09070d}));setContentView(l);label(l,"Home organization",28);label(l,"Keep your original OPPO home screen",17);label(l,"ColorOS controls icon placement. AppSort cannot directly move icons using standard Android APIs.",15);label(l,"On your home screen, long-press an empty area and look for layout or icon arrangement options. Drag related apps together to create folders.",15);action(l,"Open original home screen",()->{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));});action(l,"Choose default home app",()->startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS)));action(l,"Back to AppSort",()->finish());}
}