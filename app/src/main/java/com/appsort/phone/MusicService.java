package com.appsort.phone;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.os.IBinder;
import android.provider.OpenableColumns;
import org.json.JSONArray;

public final class MusicService extends Service {
    static volatile boolean playing;
    private MediaPlayer player;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private boolean preparing;
    private SharedPreferences prefs;
    @Override public void onCreate() {
        super.onCreate(); prefs=getSharedPreferences("music",0);
        audio=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes()).setOnAudioFocusChangeListener(change->{if(change<0 && (playing||preparing))stopSelf();}).build();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("music","Music playback",NotificationManager.IMPORTANCE_LOW));
    }
    private AudioAttributes attributes(){return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();}
    private Notification notification(){
        return new Notification.Builder(this,"music").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(prefs.getString("title","AppSort Music")).setContentText("Local music player")
                .setContentIntent(MusicWidget.picker(this,"songs")).addAction(new Notification.Action.Builder(null,playing?"Pause":"Play",MusicWidget.control(this,"toggle")).build())
                .addAction(new Notification.Action.Builder(null,"Next",MusicWidget.control(this,"next")).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        startForeground(81,notification());
        String command=intent==null?"toggle":intent.getAction();
        if("toggle".equals(command)&&(playing||preparing)){stopSelf();return START_NOT_STICKY;}
        try{
            JSONArray songs=new JSONArray(prefs.getString("songs","[]"));
            if(songs.length()==0){stopSelf();return START_NOT_STICKY;}
            int index=prefs.getInt("index",0)%songs.length();
            if("next".equals(command))index=(index+1)%songs.length();
            boolean resume="toggle".equals(command);
            int position=resume?prefs.getInt("position",0):0;
            releasePlayer();
            Uri uri=Uri.parse(songs.getString(index));
            String title="Local track";
            try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())title=c.getString(0);}
            prefs.edit().putInt("index",index).putInt("position",position).putString("title",title).putString("detail",(index+1)+" of "+songs.length()+"  ·  Local music").apply();
            if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){stopSelf();return START_NOT_STICKY;}
            player=new MediaPlayer(); player.setAudioAttributes(attributes());player.setDataSource(this,uri);preparing=true;
            player.setOnPreparedListener(p->{preparing=false;if(position>0)p.seekTo(position);p.start();playing=true;startForeground(81,notification());MusicWidget.refresh(this);});
            player.setOnCompletionListener(p->{prefs.edit().putInt("position",0).apply();if(songs.length()>1)onStartCommand(new Intent().setAction("next"),0,0);else{releasePlayer();stopSelf();}});
            player.setOnErrorListener((p,w,e)->{fail();return true;});player.prepareAsync();
        }catch(Exception ex){fail();}
        return START_NOT_STICKY;
    }
    private void fail(){prefs.edit().putString("detail","Unavailable · tap title to choose music").apply();releasePlayer();stopSelf();}
    private void releasePlayer(){playing=false;preparing=false;if(player!=null){player.release();player=null;}}
    @Override public void onDestroy(){
        if(player!=null&&playing)try{prefs.edit().putInt("position",player.getCurrentPosition()).apply();}catch(IllegalStateException ignored){}
        releasePlayer();audio.abandonAudioFocusRequest(focus);stopForeground(STOP_FOREGROUND_REMOVE);MusicWidget.refresh(this);super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
