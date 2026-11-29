package com.appsort.phone;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.RemoteViews;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;

public final class ShelfWidget extends AppWidgetProvider {
    private static final ExecutorService jobs=Executors.newSingleThreadExecutor();
    private static final String ACTION="com.appsort.studio.SHELF";
    private static final String[] orders={"A–Z","Z–A","Oldest","Newest"};
    private static final int[] backgrounds={R.drawable.tile_black,R.drawable.tile_white,R.drawable.tile_cream,R.drawable.tile_burgundy};
    private static class Entry {
        String name,pkg;
        AppFolder folder;
        long date;
        Drawable icon;
    }
    static void refresh(Context c){
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        int[] ids=mgr.getAppWidgetIds(new ComponentName(c,ShelfWidget.class));
        if(ids.length>0)c.sendBroadcast(new Intent(c,ShelfWidget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,ids));
    }
    private static PendingIntent command(Context c,int id,String op){
        Intent i=new Intent(c,ShelfWidget.class).setAction(ACTION).setData(new android.net.Uri.Builder().scheme("appsort").authority("shelf").appendPath(String.valueOf(id)).appendPath(op).build()).putExtra("widget",id).putExtra("op",op);
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE);
    }
    @Override public void onReceive(Context c,Intent i){
        boolean action=ACTION.equals(i.getAction());
        if(!action&&!AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(i.getAction())){super.onReceive(c,i);return;}
        int[] ids=action?new int[]{i.getIntExtra("widget",-1)}:i.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS);
        if(ids==null)return;
        PendingResult result=goAsync();
        jobs.execute(()->{try{for(int id:ids)render(c,id,action?i.getStringExtra("op"):"");}finally{result.finish();}});
    }
    private static void render(Context c,int id,String op){
        SharedPreferences prefs=c.getSharedPreferences("studio",0);
        PackageManager pm=c.getPackageManager();
        int sort=prefs.getInt("sort",0),page=prefs.getInt("shelfPage"+id,0);
        boolean group=prefs.getBoolean("grouped",true);
        String folder=prefs.getString("shelfFolder"+id,"");
        if("sort".equals(op)){sort=(sort+1)%4;prefs.edit().putInt("sort",sort).apply();page=0;}
        if("group".equals(op)){group=!group;prefs.edit().putBoolean("grouped",group).apply();folder="";page=0;}
        if("back".equals(op)){folder="";page=0;}
        if(op.startsWith("folder.")){folder=op.substring(7);page=0;}
        if(!group)folder="";
        ArrayList<Entry> apps=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            String pkg=r.activityInfo.packageName;if(!seen.add(pkg))continue;
            try{PackageInfo info=pm.getPackageInfo(pkg,0);Entry e=new Entry();e.name=r.loadLabel(pm).toString();e.pkg=pkg;e.date=info.firstInstallTime;
                e.folder=AppFolder.classify(e.name,info.applicationInfo.category,(info.applicationInfo.flags&ApplicationInfo.FLAG_IS_GAME)!=0);
                if(folder.isEmpty()||folder.equals(e.folder.name()))apps.add(e);
            }catch(PackageManager.NameNotFoundException ignored){}
        }
        final int mode=sort;Collator collator=Collator.getInstance();apps.sort((a,b)->AppOrder.compare(mode,collator,a.name,b.name,a.date,b.date,a.pkg,b.pkg));
        boolean overview=group&&folder.isEmpty();
        ArrayList<Entry> entries=apps;
        if(overview){entries=new ArrayList<>();for(AppFolder f:AppFolder.values())for(Entry e:apps)if(e.folder==f){entries.add(e);break;}}
        int pages=Math.max(1,(entries.size()+5)/6);
        if("next".equals(op))page++;if("prev".equals(op))page--;page=Math.max(0,Math.min(page,pages-1));
        prefs.edit().putString("shelfFolder"+id,folder).putInt("shelfPage"+id,page).apply();
        Style style=Style.read(c);RemoteViews panel=new RemoteViews(c.getPackageName(),R.layout.shelf);
        panel.setInt(R.id.shelfPanel,"setBackgroundResource",backgrounds[style.ordinal()]);
        int[] controls={R.id.shelfGroup,R.id.shelfSort,R.id.shelfPrev,R.id.shelfNext};String[] cmds={folder.isEmpty()?"group":"back","sort","prev","next"};
        String[] captions={folder.isEmpty()?(group?"Folders":"Apps"):"‹ "+AppFolder.valueOf(folder).title,orders[sort],"‹", "›"};
        for(int k=0;k<4;k++){panel.setTextViewText(controls[k],captions[k]);panel.setTextColor(controls[k],style.ink);panel.setOnClickPendingIntent(controls[k],command(c,id,cmds[k]));}
        panel.setTextViewText(R.id.shelfPage,(page+1)+" / "+pages);panel.setTextColor(R.id.shelfPage,style.muted);
        panel.removeAllViews(R.id.shelfA);panel.removeAllViews(R.id.shelfB);
        for(int k=page*6;k<Math.min(entries.size(),(page+1)*6);k++){
            Entry e=entries.get(k);RemoteViews cell=new RemoteViews(c.getPackageName(),R.layout.shelf_cell);
            cell.setTextViewText(R.id.shelfLabel,overview?e.folder.title:e.name);cell.setTextColor(R.id.shelfLabel,style.ink);
            try{Drawable d=pm.getApplicationIcon(e.pkg);Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);d.setBounds(0,0,80,80);d.draw(new Canvas(b));cell.setImageViewBitmap(R.id.shelfIcon,b);}catch(PackageManager.NameNotFoundException ignored){}
            PendingIntent tap=overview?command(c,id,"folder."+e.folder.name()):PendingIntent.getActivity(c,0,new Intent(c,IconLaunch.class).setData(android.net.Uri.fromParts("appsort",e.pkg,null)).putExtra("target",e.pkg),PendingIntent.FLAG_IMMUTABLE);
            cell.setOnClickPendingIntent(R.id.shelfCell,tap);panel.addView((k%6)<3?R.id.shelfA:R.id.shelfB,cell);
        }
        AppWidgetManager.getInstance(c).updateAppWidget(id,panel);
    }
}
