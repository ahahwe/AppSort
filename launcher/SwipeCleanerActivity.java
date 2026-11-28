package com.appsort.phone;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
public class SwipeCleanerActivity extends Activity {
 final ArrayList<ApplicationInfo> apps=new ArrayList<>();
 int index=0,removed=0,kept=0; String pending; LinearLayout root,card; float down;
 android.content.SharedPreferences prefs;
 int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("swipe_protected",0);for(ApplicationInfo a:getPackageManager().getInstalledApplications(0))if((a.flags&ApplicationInfo.FLAG_SYSTEM)==0&&!a.packageName.equals(getPackageName())&&!prefs.getBoolean(a.packageName,false)&&getPackageManager().getLaunchIntentForPackage(a.packageName)!=null)apps.add(a);apps.sort((a,c)->a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(c.loadLabel(getPackageManager()).toString()));show();}
 TextView label(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setGravity(17);t.setPadding(dp(8),dp(12),dp(8),dp(12));l.addView(t);return t;}
 GradientDrawable bg(int a,int b){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(24));return d;}
 void show(){root=new LinearLayout(this);root.setOrientation(1);root.setGravity(17);root.setPadding(dp(20),dp(20),dp(20),dp(20));root.setBackground(bg(0xff291443,0xff09070e));setContentView(root);label(root,"Smart Cleanup",28);label(root,index+" / "+apps.size()+" reviewed",15);if(index>=apps.size()){label(root,"Removed: "+removed+"   Kept: "+kept,20);label(root,"Session complete",24);return;}ApplicationInfo a=apps.get(index);card=new LinearLayout(this);card.setOrientation(1);card.setGravity(17);card.setBackground(bg(0xff493066,0xff21152f));root.addView(card,new LinearLayout.LayoutParams(-1,0,1));ImageView icon=new ImageView(this);icon.setImageDrawable(a.loadIcon(getPackageManager()));card.addView(icon,new LinearLayout.LayoutParams(dp(88),dp(88)));label(card,a.loadLabel(getPackageManager()).toString(),26);try{PackageInfo p=getPackageManager().getPackageInfo(a.packageName,0);label(card,"Installed "+java.text.DateFormat.getDateInstance().format(new Date(p.firstInstallTime)),15);label(card,"APK size "+android.text.format.Formatter.formatFileSize(this,new java.io.File(a.sourceDir).length()),15);}catch(Exception e){}card.setOnTouchListener((v,e)->{switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:down=e.getRawX();return true;case MotionEvent.ACTION_MOVE:card.setTranslationX((e.getRawX()-down)*.55f);return true;case MotionEvent.ACTION_UP:float delta=e.getRawX()-down;card.animate().translationX(0).setDuration(120).start();if(delta>dp(90))keep();else if(delta<-dp(90))uninstall();return true;case MotionEvent.ACTION_CANCEL:card.setTranslationX(0);return true;}return true;});LinearLayout buttons=new LinearLayout(this);root.addView(buttons);TextView left=label(buttons,"← Uninstall",18),right=label(buttons,"Keep →",18);left.setTextColor(0xffff8194);right.setTextColor(0xff73e2ad);left.setOnClickListener(v->uninstall());right.setOnClickListener(v->keep());label(root,"Swipe left to remove · right to protect",13);}
 void keep(){if(pending!=null)return;prefs.edit().putBoolean(apps.get(index).packageName,true).apply();kept++;index++;show();}
 void uninstall(){if(pending!=null)return;pending=apps.get(index).packageName;try{Intent i=new Intent(Intent.ACTION_UNINSTALL_PACKAGE,Uri.parse("package:"+pending));i.putExtra(Intent.EXTRA_RETURN_RESULT,true);startActivityForResult(i,42);}catch(Exception e){pending=null;Toast.makeText(this,"Uninstall unavailable",0).show();}}
 protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=42||pending==null)return;try{getPackageManager().getPackageInfo(pending,0);Toast.makeText(this,"App not removed",0).show();}catch(PackageManager.NameNotFoundException e){removed++;index++;}pending=null;show();}
}