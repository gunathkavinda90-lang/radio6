package com.gtaviradio.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;
import java.util.ArrayList;
import java.util.List;

public class PlayerService extends MediaBrowserService {
  static PlayerService inst;
  static final Handler H = new Handler(Looper.getMainLooper());
  MediaSession ms;
  boolean fg, playing;
  String title = "", artist = "";

  @Override public void onCreate() {
    super.onCreate();
    inst = this;
    ms = new MediaSession(this, "player");
    ms.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
    ms.setCallback(new MediaSession.Callback() {
      @Override public void onPlay() { MainActivity.cmd("play"); }
      @Override public void onPause() { MainActivity.cmd("pause"); }
      @Override public void onSkipToNext() { MainActivity.cmd("next"); }
      @Override public void onSkipToPrevious() { MainActivity.cmd("prev"); }
    });
    ms.setActive(true);
    setSessionToken(ms.getSessionToken());
    push();
  }

  @Override public BrowserRoot onGetRoot(String pkg, int uid, Bundle hints) { return new BrowserRoot("root", null); }

  @Override public void onLoadChildren(String id, Result<List<MediaBrowser.MediaItem>> res) { res.sendResult(new ArrayList<MediaBrowser.MediaItem>()); }

  static void upd(final String t, final String a, final boolean p) {
    H.post(new Runnable() { public void run() { PlayerService s = inst; if (s != null) { s.title = t; s.artist = a; s.playing = p; s.push(); } } });
  }

  void push() {
    ms.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).putString(MediaMetadata.METADATA_KEY_ARTIST, artist).build());
    long acts = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
    ms.setPlaybackState(new PlaybackState.Builder().setActions(acts).setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build());
    if (playing || fg) note();
  }

  void note() {
    try {
      NotificationManager nm = getSystemService(NotificationManager.class);
      Notification.Builder b;
      if (Build.VERSION.SDK_INT >= 26) {
        nm.createNotificationChannel(new NotificationChannel("play", "Playback", NotificationManager.IMPORTANCE_LOW));
        b = new Notification.Builder(this, "play");
      } else b = new Notification.Builder(this);
      Intent i = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
      int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
      b.setContentTitle(title.isEmpty() ? "Playing" : title).setContentText(artist).setSmallIcon(android.R.drawable.ic_media_play)
        .setContentIntent(PendingIntent.getActivity(this, 0, i, fl)).setOngoing(playing)
        .setStyle(new Notification.MediaStyle().setMediaSession(ms.getSessionToken()));
      Notification n = b.build();
      if (!fg) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(1, n);
        fg = true;
      } else nm.notify(1, n);
    } catch (RuntimeException e) { }
  }

  @Override public void onDestroy() { inst = null; ms.release(); super.onDestroy(); }
}
