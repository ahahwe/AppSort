package com.appsort.phone;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.widget.RemoteViews;
import java.util.Locale;
import java.io.*;

public abstract class PackWidget extends AppWidgetProvider {
    static final Class<?>[] TYPES={AlbumWidget.class,MiniWidget.class,ClockWidget.class};
    static boolean allowed(Context c){ComponentName component=new ComponentName(c,Listening.class); if(android.os.Build.VERSION.SDK_INT>=27)return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(component); String list=android.provider.Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");if(list!=null)for(String name:list.split(":"))if(component.equals(ComponentName.unflattenFromString(name)))return true;return false;}
    static void refresh(Context c){
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        for(Class<?> t:TYPES){ComponentName n=new ComponentName(c,t);if(mgr.getAppWidgetIds(n).length>0)mgr.updateAppWidget(n,layout(c,t));}
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){m.updateAppWidget(ids,layout(c,getClass()));}
    static boolean playing(MediaController m){PlaybackState s=m==null?null:m.getPlaybackState();return s!=null&&(s.getState()==PlaybackState.STATE_PLAYING||s.getState()==PlaybackState.STATE_BUFFERING);}
    static RemoteViews layout(Context c,Class<?> t){
        boolean clock=t==ClockWidget.class;Style st=Style.read(c);
        RemoteViews v=new RemoteViews(c.getPackageName(),clock?R.layout.pack_clock:t==AlbumWidget.class?R.layout.pack_album:R.layout.pack_mini);
        int[] backgrounds={R.drawable.tile_black,R.drawable.tile_white,R.drawable.tile_cream,R.drawable.tile_burgundy};
        v.setInt(R.id.panel,"setBackgroundResource",backgrounds[st.ordinal()]);
        PendingIntent setup=PendingIntent.getActivity(c,89,new Intent(c,PacksActivity.class),PendingIntent.FLAG_IMMUTABLE);
        if(clock){v.setTextColor(R.id.time,st.ink);v.setTextColor(R.id.day,st.muted);v.setOnClickPendingIntent(R.id.panel,setup);return v;}
        MediaController m=Listening.current(c);MediaMetadata data=m==null?null:m.getMetadata();
        CharSequence title=data==null?null:data.getDescription().getTitle();
        String artist=data==null?null:data.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if(artist==null&&m!=null)try{artist=c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(m.getPackageName(),0)).toString();}catch(Exception ignored){}
        v.setTextViewText(R.id.song,title!=null?title:m!=null?"Media playback":allowed(c)?"Nothing playing":"Enable music access");
        v.setTextViewText(R.id.artist,artist!=null?artist:allowed(c)?"Start your music app":"Open AppSort Packs");
        v.setTextColor(R.id.song,st.ink);v.setTextColor(R.id.artist,st.muted);
        Bitmap art=data==null?null:data.getDescription().getIconBitmap();
        if(art==null)try(InputStream in=c.getAssets().open(st.name().toLowerCase(Locale.ROOT)+"-small.jpg")){art=BitmapFactory.decodeStream(in);}catch(IOException ignored){}
        if(art!=null){int edge=Math.min(art.getWidth(),art.getHeight());Bitmap sq=Bitmap.createBitmap(art,(art.getWidth()-edge)/2,(art.getHeight()-edge)/2,edge,edge);v.setImageViewBitmap(R.id.art,Bitmap.createScaledBitmap(sq,160,160,true));}
        PendingIntent open=m==null?null:m.getSessionActivity();
        v.setOnClickPendingIntent(R.id.art,open==null?setup:open);v.setOnClickPendingIntent(R.id.song,open==null?setup:open);
        int[] ids={R.id.prev,R.id.toggle,R.id.forward};String[] keys={"previous","toggle","next"};
        long[] mask={PlaybackState.ACTION_SKIP_TO_PREVIOUS,PlaybackState.ACTION_PLAY_PAUSE|(playing(m)?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY),PlaybackState.ACTION_SKIP_TO_NEXT};
        PlaybackState state=m==null?null:m.getPlaybackState();v.setTextViewText(R.id.toggle,playing(m)?"Ⅱ":"▶");
        for(int i=0;i<ids.length;i++){
            boolean enabled=state!=null&&(state.getActions()&mask[i])!=0;
            v.setBoolean(ids[i],"setEnabled",enabled);v.setTextColor(ids[i],enabled?st.ink:st.muted);
            Intent intent=new Intent(c,t).setAction("packs."+keys[i]);if(m!=null)intent.putExtra("token",m.getSessionToken());
            v.setOnClickPendingIntent(ids[i],PendingIntent.getBroadcast(c,i,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        }
        return v;
    }
    @Override public void onReceive(Context c,Intent i){
        String a=i.getAction();if(a==null||!a.startsWith("packs.")){super.onReceive(c,i);return;}
        MediaController m=Listening.current(c);if(m==null||!m.getSessionToken().equals(i.getParcelableExtra("token"))){refresh(c);return;}
        MediaController.TransportControls controls=m.getTransportControls();
        switch(a){case "packs.previous":controls.skipToPrevious();break;case "packs.next":controls.skipToNext();break;case "packs.toggle":if(playing(m))controls.pause();else controls.play();break;}
    }
}
