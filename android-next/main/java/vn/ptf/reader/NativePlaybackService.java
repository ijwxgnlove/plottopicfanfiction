package vn.ptf.reader;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.view.SurfaceHolder;
import android.graphics.Color;

/** One decoder survives Activity pause, screen lock, and surface replacement. */
public final class NativePlaybackService extends Service {
 static NativePlaybackService running;
 String id,status="Đang kết nối video…";
 MediaPlayer player;
 NativeVideoActivity.RangeSource source;
 SurfaceHolder surface;
 int position,duration,width,height,generation;
 boolean prepared,playingWanted=true,direct,finished,failed,seeking;
 int seekTarget;
 private AudioManager audio;
 private MediaSession session;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final AudioManager.OnAudioFocusChangeListener focus=change->{if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){playingWanted=false;pause();}};
 private final Runnable ticker=new Runnable(){public void run(){capture();publish();handler.postDelayed(this,1000);}};
 @Override public void onCreate(){super.onCreate();running=this;audio=(AudioManager)getSystemService(AUDIO_SERVICE);if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("ptf_native_video","Ăn đêm · Phát nền",NotificationManager.IMPORTANCE_LOW));session=new MediaSession(this,"PTF-video");session.setCallback(new MediaSession.Callback(){public void onPlay(){resume();}public void onPause(){pause();}public void onStop(){stopSelf();}public void onSeekTo(long p){seek((int)Math.min(Integer.MAX_VALUE,p));}});session.setActive(true);handler.post(ticker);}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null){stopSelf();return START_NOT_STICKY;}
  String op=i.getAction();
  if("stop".equals(op)){stopSelf();return START_NOT_STICKY;}
  if("toggle".equals(op)){if(playingWanted)pause();else resume();return START_NOT_STICKY;}
  String next=i.getStringExtra("id");
  if(next==null||!next.matches("[0-9a-f]{64}")){stopSelf();return START_NOT_STICKY;}
  if(next.equals(id))return START_NOT_STICKY;
  id=next;position=Math.max(0,i.getIntExtra("position",0));playingWanted=true;direct=false;failed=false;finished=false;
  startForeground(86,notification());load();return START_NOT_STICKY;
 }
 void attach(SurfaceHolder h){surface=h;if(player!=null)try{player.setDisplay(h);}catch(Exception ignored){}}
 void detach(SurfaceHolder h){if(surface==h){surface=null;if(player!=null)try{player.setDisplay(null);}catch(Exception ignored){}}}
 void capture(){if(prepared&&player!=null&&!seeking)try{position=player.getCurrentPosition();}catch(Exception ignored){}}
 private void release(){generation++;prepared=false;seeking=false;MediaPlayer old=player;player=null;NativeVideoActivity.RangeSource rs=source;source=null;if(rs!=null)rs.close();if(old!=null)try{old.release();}catch(Exception ignored){}}
 private void load(){
  release();failed=false;finished=false;status="Đang kết nối video…";duration=width=height=0;final int g=generation;
  final MediaPlayer m=new MediaPlayer();player=m;
  if(surface!=null&&surface.getSurface().isValid())m.setDisplay(surface);
  m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
  m.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
  m.setOnPreparedListener(p->{if(g!=generation)return;prepared=true;status="";duration=p.getDuration();width=p.getVideoWidth();height=p.getVideoHeight();if(position>0)seek(position);if(playingWanted)resume();publish();});
  m.setOnSeekCompleteListener(p->{if(g==generation){seeking=false;capture();status="";publish();}});
  m.setOnVideoSizeChangedListener((p,w,h)->{if(g==generation){width=w;height=h;}});
  m.setOnInfoListener((p,what,extra)->{if(g==generation){if(what==MediaPlayer.MEDIA_INFO_BUFFERING_START)status="Đang tải đoạn video…";if(what==MediaPlayer.MEDIA_INFO_BUFFERING_END)status="";}return false;});
  m.setOnCompletionListener(p->{if(g==generation){position=duration;playingWanted=false;finished=true;publish();}});
  m.setOnErrorListener((p,what,extra)->{if(g==generation)failure();return true;});
  String url=VideoRange.UPSTREAM+id;final boolean useDirect=direct;final NativeVideoActivity.RangeSource rs=useDirect?null:new NativeVideoActivity.RangeSource(url);source=rs;
  new Thread(()->{try{if(useDirect)m.setDataSource(url);else m.setDataSource(rs);handler.post(()->{if(g==generation)try{m.prepareAsync();}catch(Exception ex){failure();}});}catch(Exception ex){handler.post(()->{if(g==generation)failure();});}},"PTF-video-source").start();
  handler.postDelayed(()->{if(g==generation&&!prepared)failure();},45000);
 }
 private void failure(){capture();if(!direct){direct=true;load();return;}release();failed=true;playingWanted=false;status="Chưa phát được video. Kiểm tra mạng rồi thử lại.";publish();}
 void retry(){capture();direct=false;playingWanted=true;load();}
 void seek(int target){if(!prepared||player==null)return;try{position=Math.max(0,Math.min(target,duration));seekTarget=position;seeking=true;status="Đang tải đoạn video…";if(Build.VERSION.SDK_INT>=26)player.seekTo(position,MediaPlayer.SEEK_CLOSEST_SYNC);else player.seekTo(position);publish();}catch(Exception ignored){seeking=false;}}
 void pause(){playingWanted=false;if(prepared&&player!=null)try{player.pause();}catch(Exception ignored){}capture();publish();}
 void resume(){if(failed){retry();return;}playingWanted=true;if(prepared&&player!=null)try{if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED){if(finished){finished=false;seek(0);}player.start();}else playingWanted=false;}catch(Exception ex){failure();}publish();}
 boolean playing(){if(prepared&&player!=null)try{return player.isPlaying();}catch(Exception ignored){}return false;}
 private Notification notification(){
  PendingIntent launch=PendingIntent.getActivity(this,86,new Intent(this,NativeVideoActivity.class).putExtra("id",id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent toggle=PendingIntent.getService(this,87,new Intent(this,NativePlaybackService.class).setAction("toggle"),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent stop=PendingIntent.getService(this,88,new Intent(this,NativePlaybackService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"ptf_native_video"):new Notification.Builder(this);
  return b.setContentTitle("Ăn đêm cùng Audio").setContentText(playingWanted?"Đang phát · Có thể tắt màn hình":"Đã tạm dừng").setSmallIcon(android.R.drawable.ic_media_play).setContentIntent(launch).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(playingWanted).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1)).addAction(playingWanted?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,playingWanted?"Tạm dừng":"Phát",toggle).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Dừng",stop).build();
 }
 private void publish(){if(id==null||session==null)return;try{session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"Ăn đêm cùng Audio").putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build());session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO).setState(playing()?PlaybackState.STATE_PLAYING:playingWanted?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED,position,playing()?1:0).build());getSystemService(NotificationManager.class).notify(86,notification());}catch(Exception ignored){}}
 @Override public void onDestroy(){capture();handler.removeCallbacksAndMessages(null);release();if(audio!=null)audio.abandonAudioFocus(focus);if(session!=null){session.setActive(false);session.release();}stopForeground(true);running=null;super.onDestroy();}
}
