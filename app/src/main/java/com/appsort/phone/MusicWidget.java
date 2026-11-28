package com.appsort.phone;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.widget.RemoteViews;
import java.io.File;

public final class MusicWidget extends AppWidgetProvider {
    static final String CHANGED="com.appsort.phone.PLAYER_CHANGED";
    static RemoteViews layout(Context c) {
        SharedPreferences p=c.getSharedPreferences("music",0);
        Style theme=Style.read(c);
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.player);
        v.setInt(R.id.player,"setBackgroundColor",theme.surface);
        for(int id:new int[]{R.id.track,R.id.play,R.id.next})v.setTextColor(id,theme.ink);
        v.setTextColor(R.id.detail,theme.muted);
        v.setTextViewText(R.id.track,p.getString("title","Choose music"));
        v.setTextViewText(R.id.detail,p.getString("detail","Tap the cover to add a photo"));
        v.setTextViewText(R.id.play,MusicService.playing ? "Ⅱ":"▶");
        File file=new File(c.getFilesDir(),"cover.jpg");
        Bitmap image=file.exists()?BitmapFactory.decodeFile(file.getPath()):null;
        if(image!=null)v.setImageViewBitmap(R.id.cover,image);
        else v.setImageViewResource(R.id.cover,R.drawable.record);
        PendingIntent songs=picker(c,"songs");
        v.setOnClickPendingIntent(R.id.cover,picker(c,"photo"));
        v.setOnClickPendingIntent(R.id.track,songs); v.setOnClickPendingIntent(R.id.detail,songs);
        boolean any=p.contains("songs");
        v.setOnClickPendingIntent(R.id.play,any?control(c,"toggle"):songs);
        v.setOnClickPendingIntent(R.id.next,any?control(c,"next"):songs);
        return v;
    }
    static PendingIntent picker(Context c,String what) {
        Intent i=new Intent(c,MusicPicker.class).setAction(what);
        return PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static PendingIntent control(Context c,String command) {
        return PendingIntent.getForegroundService(c,0,new Intent(c,MusicService.class).setAction(command),PendingIntent.FLAG_IMMUTABLE);
    }
    static void refresh(Context c) {
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        mgr.updateAppWidget(new ComponentName(c,MusicWidget.class),layout(c));
        c.sendBroadcast(new Intent(CHANGED).setPackage(c.getPackageName()));
    }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids) {manager.updateAppWidget(ids,layout(c));}
}
