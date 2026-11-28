package com.appsort.phone;

import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.service.notification.NotificationListenerService;
import java.util.*;

public final class Listening extends NotificationListenerService {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<MediaSession.Token,Observer> watched=new HashMap<>();
    private MediaSessionManager manager;
    private final Runnable update=()->PackWidget.refresh(this);
    private final MediaSessionManager.OnActiveSessionsChangedListener changes=this::sync;
    private void schedule(){handler.removeCallbacks(update);handler.postDelayed(update,100);}
    private final class Observer extends MediaController.Callback {
        final MediaController controller;
        Observer(MediaController c){controller=c;}
        public void onMetadataChanged(MediaMetadata m){schedule();}
        public void onPlaybackStateChanged(PlaybackState s){schedule();}
        public void onSessionDestroyed(){schedule();}
    }
    private void sync(List<MediaController> sessions){
        Set<MediaSession.Token> active=new HashSet<>();
        if(sessions!=null)for(MediaController c:sessions){
            MediaSession.Token token=c.getSessionToken();active.add(token);
            if(!watched.containsKey(token)){Observer obs=new Observer(c);watched.put(token,obs);c.registerCallback(obs,handler);}
        }
        Iterator<Map.Entry<MediaSession.Token,Observer>> it=watched.entrySet().iterator();
        while(it.hasNext()){Map.Entry<MediaSession.Token,Observer> e=it.next();if(!active.contains(e.getKey())){e.getValue().controller.unregisterCallback(e.getValue());it.remove();}}
        schedule();
    }
    @Override public void onListenerConnected(){
        manager=getSystemService(MediaSessionManager.class);ComponentName me=new ComponentName(this,Listening.class);
        try{manager.addOnActiveSessionsChangedListener(changes,me,handler);sync(manager.getActiveSessions(me));}catch(SecurityException e){schedule();}
    }
    private void clear(){
        if(manager!=null)manager.removeOnActiveSessionsChangedListener(changes);
        for(Observer o:watched.values())o.controller.unregisterCallback(o);
        watched.clear();handler.removeCallbacks(update);manager=null;
    }
    @Override public void onListenerDisconnected(){clear();PackWidget.refresh(this);}
    @Override public void onDestroy(){clear();super.onDestroy();}
    static MediaController current(Context c){
        try{
            MediaController paused=null;
            for(MediaController m:c.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(c,Listening.class))){
                PlaybackState s=m.getPlaybackState();if(s==null)continue;
                if(s.getState()==PlaybackState.STATE_PLAYING||s.getState()==PlaybackState.STATE_BUFFERING)return m;
                if(paused==null&&s.getState()==PlaybackState.STATE_PAUSED)paused=m;
            }
            return paused;
        }catch(SecurityException e){return null;}
    }
}
