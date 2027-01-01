package vn.ptf.reader;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;

/** Foreground service is armed while the trusted web player is actively playing.
 * On activity pause the same service takes over audio at the last reported position. */
public final class ListenerService extends Service {
 static ListenerService running;
 static int position;
 static boolean requested,handedOff;
 static String media,url;
 private MediaPlayer player;
 private boolean ready;
 private int generation;
 private AudioManager audio;
 private MediaSession session;
 private Handler handler = new Handler(Looper.getMainLooper());
 private final Runnable tick = new Runnable(){public void run(){capture();publish();handler.postDelayed(this,1000);}};
 private final AudioManager.OnAudioFocusChangeListener focus = change->{if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)pause();};
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){
  super.onCreate();running=this;audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  PtfNotificationJob.channels(this);
  session=new MediaSession(this,"PTF Audio");
  session.setCallback(new MediaSession.Callback(){
   @Override public void onPlay(){resume();}
   @Override public void onPause(){pause();}
   @Override public void onStop(){requested=false;capture();stopSelf();}
   @Override public void onSeekTo(long p){if(ready&&player!=null)try{player.seekTo((int)Math.max(0,Math.min(Integer.MAX_VALUE,p)));}catch(Exception ignored){}}
  });
  session.setActive(true);handler.post(tick);
 }
 private static boolean valid(String id,String u){
  if(id==null||u==null||!id.matches("[0-9a-f]{64}"))return false;
  String prefix="https://ptf-ijwxgnlove-visibility.pages.dev/media/"+id+"/";
  return u.equals("https://ptf-ijwxgnlove-api.pages.dev/ptf-media/work/"+id)||u.equals(VideoRange.UPSTREAM+id)||u.startsWith(prefix)&&u.substring(prefix.length()).matches("[0-9a-f]{64}");
 }
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null){stopSelf();return START_NOT_STICKY;}
  String op=i.getAction();
  if("stop".equals(op)){requested=false;capture();stopSelf();return START_NOT_STICKY;}
  if("toggle".equals(op)){if(requested)pause();else resume();return START_NOT_STICKY;}
  String id=i.getStringExtra("id"),link=i.getStringExtra("url");
  if(!valid(id,link)){stopSelf();return START_NOT_STICKY;}
  if("arm".equals(op)&&handedOff)return START_NOT_STICKY;
  media=id;url=link;position=Math.max(0,i.getIntExtra("position",0));requested=true;
  if("arm".equals(op)){handedOff=false;startForeground(25,notification());return START_NOT_STICKY;}
  if(!"handoff".equals(op)){stopSelf();return START_NOT_STICKY;}
  handedOff=true;startForeground(25,notification());load();return START_NOT_STICKY;
 }
 private void release(){generation++;ready=false;MediaPlayer old=player;player=null;if(old!=null)try{old.release();}catch(Exception ignored){}}
 private void load(){
  release();final int token=generation;
  final MediaPlayer m=new MediaPlayer();player=m;
  m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
  m.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
  m.setOnCompletionListener(p->{if(token==generation){capture();requested=false;stopSelf();}});
  m.setOnErrorListener((p,what,extra)->{if(token==generation){capture();requested=false;stopSelf();}return true;});
  m.setOnPreparedListener(p->{if(token!=generation)return;ready=true;if(!requested)return;try{
   if(position>0){p.setOnSeekCompleteListener(v->{if(token==generation&&requested)resume();});if(Build.VERSION.SDK_INT>=26)p.seekTo(position,MediaPlayer.SEEK_CLOSEST);else p.seekTo(position);}
   else resume();
  }catch(Exception ignored){requested=false;stopSelf();}});
  String current=url;
  new Thread(()->{try{m.setDataSource(current);handler.post(()->{if(token==generation)try{m.prepareAsync();}catch(Exception e){requested=false;stopSelf();}});}catch(Exception e){handler.post(()->{if(token==generation){requested=false;stopSelf();}});}},"ptf-background-source").start();
  handler.postDelayed(()->{if(token==generation&&!ready){requested=false;stopSelf();}},45000);
 }
 private void resume(){
  if(!handedOff)return;
  requested=true;
  if(ready&&player!=null)try{
   if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)player.start();else requested=false;
  }catch(Exception e){requested=false;}
  publish();
 }
 private void pause(){if(!handedOff)return;requested=false;if(ready&&player!=null)try{player.pause();}catch(Exception ignored){}capture();publish();}
 static void capture(){if(running!=null&&running.ready&&running.player!=null)try{position=running.player.getCurrentPosition();}catch(Exception ignored){}}
 private Notification notification(){
  PendingIntent launch=PendingIntent.getActivity(this,25,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"ptf_media93"):new Notification.Builder(this);
  b.setContentTitle("Ăn đêm cùng Audio").setSmallIcon(android.R.drawable.ic_media_play).setContentIntent(launch).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setOnlyAlertOnce(true);
  if(handedOff){
   PendingIntent toggle=PendingIntent.getService(this,26,new Intent(this,ListenerService.class).setAction("toggle"),PendingIntent.FLAG_IMMUTABLE);
   PendingIntent stop=PendingIntent.getService(this,27,new Intent(this,ListenerService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
   b.setContentText(requested?"Đang phát nền":"Đã tạm dừng").setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1)).addAction(requested?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,requested?"Tạm dừng":"Phát",toggle).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Dừng",stop);
  }else b.setContentText("Đang phát trong PTF").setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()));
  return b.build();
 }
 private void publish(){
  if(media==null||session==null)return;
  try{
   boolean playing=ready&&player!=null&&player.isPlaying();
   long duration=ready&&player!=null?player.getDuration():-1;
   session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"Ăn đêm cùng Audio").putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build());
   session.setPlaybackState(new PlaybackState.Builder().setActions(handedOff?PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO:0).setState(playing||!handedOff?PlaybackState.STATE_PLAYING:requested?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED,position,playing?1:0).build());
   getSystemService(NotificationManager.class).notify(25,notification());
  }catch(Exception ignored){}
 }
 @Override public void onDestroy(){
  capture();handler.removeCallbacksAndMessages(null);release();if(audio!=null)audio.abandonAudioFocus(focus);
  if(session!=null){session.setActive(false);session.release();}
  stopForeground(true);running=null;super.onDestroy();
 }
}
