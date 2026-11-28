package com.appsort.phone;
import android.accessibilityservice.*;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.*;
import android.os.*;
import android.widget.Toast;
public class HomeArrangeService extends AccessibilityService {
 static HomeArrangeService active;
 public void onServiceConnected(){active=this;}
 public void onAccessibilityEvent(AccessibilityEvent e){}
 public void onInterrupt(){}
 public void onDestroy(){active=null;super.onDestroy();}
 public boolean drag(int x,int y,int tx,int ty){
 AccessibilityNodeInfo root=getRootInActiveWindow();
 if(root==null)return false;
 String pkg=String.valueOf(root.getPackageName());root.recycle();
 Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
 android.content.pm.ResolveInfo ri=getPackageManager().resolveActivity(home,0);
 if(ri==null||!pkg.equals(ri.activityInfo.packageName))return false;
 Path hold=new Path();hold.moveTo(x,y);
 GestureDescription.StrokeDescription first=new GestureDescription.StrokeDescription(hold,0,650,true);
 return dispatchGesture(new GestureDescription.Builder().addStroke(first).build(),new GestureResultCallback(){
 public void onCompleted(GestureDescription g){Path p=new Path();p.moveTo(x,y);p.lineTo(tx,ty);dispatchGesture(new GestureDescription.Builder().addStroke(first.continueStroke(p,0,850,false)).build(),null,null);}
 },null);
 }
}