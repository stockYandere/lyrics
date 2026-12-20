package com.lyricsnote.app;

import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import java.util.*;

final class Playback {
    final String query;
    final long length;
    final boolean playing;
    Playback(String query,long length,boolean playing) {
        this.query=query; this.length=length; this.playing=playing;
    }
    private static String value(MediaMetadata m,String key) {
        CharSequence value=m.getText(key);
        return value==null?"":value.toString().trim();
    }
    static List<Playback> current(Context ctx) {
        MediaSessionManager manager=(MediaSessionManager)ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
        ComponentName access=new ComponentName(ctx,PlaybackAccess.class);
        if(android.os.Build.VERSION.SDK_INT>=27 &&
           !ctx.getSystemService(android.app.NotificationManager.class).isNotificationListenerAccessGranted(access))
            throw new SecurityException();
        List<Playback> active=new ArrayList<>(),paused=new ArrayList<>();
        for(MediaController controller:manager.getActiveSessions(access)) {
            MediaMetadata m=controller.getMetadata();
            PlaybackState state=controller.getPlaybackState();
            if(m==null || state==null) continue;
            boolean playing=state.getState()==PlaybackState.STATE_PLAYING;
            if(!playing && state.getState()!=PlaybackState.STATE_PAUSED && state.getState()!=PlaybackState.STATE_BUFFERING) continue;
            String title=value(m,MediaMetadata.METADATA_KEY_TITLE);
            if(title.isEmpty()) title=value(m,MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            if(title.isEmpty()) continue;
            String artist=value(m,MediaMetadata.METADATA_KEY_ARTIST);
            if(artist.isEmpty()) artist=value(m,MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            String query=SongQuery.fromPlayer(title,artist);
            if(!query.isEmpty()) (playing?active:paused).add(new Playback(query,m.getLong(MediaMetadata.METADATA_KEY_DURATION),playing));
        }
        return active.isEmpty()?paused:active;
    }
}
