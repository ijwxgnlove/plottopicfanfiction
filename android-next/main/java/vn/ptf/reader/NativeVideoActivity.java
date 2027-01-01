package vn.ptf.reader;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.MediaDataSource;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
public final class NativeVideoActivity extends Activity implements SurfaceHolder.Callback {
 private String id;private int position,width,height;private boolean seeking,started,closing;
 private SurfaceView film;private FrameLayout stage;private TextView status,clock;private SeekBar seek;private Button play,retry;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private NativePlaybackService service(){NativePlaybackService s=NativePlaybackService.running;return s!=null&&id.equals(s.id)?s:null;}
 private final Runnable ticker=new Runnable(){public void run(){
  NativePlaybackService s=service();if(s!=null){started=true;if(film.getHolder().getSurface().isValid()&&s.surface!=film.getHolder())s.attach(film.getHolder());status.setText(s.status);status.setVisibility(s.status.isEmpty()?View.GONE:View.VISIBLE);retry.setVisibility(s.failed?View.VISIBLE:View.GONE);seek.setEnabled(s.prepared);play.setEnabled(s.prepared||s.failed);if(!seeking){s.capture();position=s.position;seek.setMax(Math.max(0,s.duration));seek.setProgress(position);clock.setText(time(position)+" / "+time(s.duration));}play.setText(s.playingWanted?"Tạm dừng":"Phát");if(width!=s.width||height!=s.height){width=s.width;height=s.height;fit(width,height);}}
  else if(started&&!closing){status.setText("Đã dừng phát.");status.setVisibility(View.VISIBLE);play.setEnabled(false);retry.setVisibility(View.VISIBLE);}
  handler.postDelayed(this,400);
 }};
 @Override public void onCreate(Bundle state){super.onCreate(state);id=getIntent().getStringExtra("id");if(id==null||!id.matches("[0-9a-f]{64}")){super.finish();return;}position=Math.max(0,getIntent().getIntExtra("position",0));if(state!=null)position=state.getInt("position",position);
 getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
 LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(button("‹ Quay lại",v->finish()));TextView title=new TextView(this);title.setText("Ăn đêm cùng Audio · Phát nền");title.setTextColor(Color.WHITE);title.setPadding(12,0,0,0);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
 stage=new FrameLayout(this);film=new SurfaceView(this);stage.addView(film,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));film.getHolder().addCallback(this);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
 status=new TextView(this);status.setText("Đang kết nối video…");status.setTextColor(Color.WHITE);status.setGravity(Gravity.CENTER);stage.addView(status,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
 retry=button("Thử lại",v->{NativePlaybackService s=service();if(s!=null)s.retry();else startPlayback();});stage.addView(retry,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));retry.setVisibility(View.GONE);
 seek=new SeekBar(this);seek.setEnabled(false);root.addView(seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){seeking=true;}public void onProgressChanged(SeekBar b,int n,boolean user){if(user)clock.setText(time(n)+" / "+time(b.getMax()));}public void onStopTrackingTouch(SeekBar b){seeking=false;NativePlaybackService s=service();if(s!=null)s.seek(b.getProgress());}});
 LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER);controls.addView(button("−10s",v->{NativePlaybackService s=service();if(s!=null)s.seek(position-10000);}));play=button("Phát",v->{NativePlaybackService s=service();if(s!=null){if(s.playingWanted)s.pause();else s.resume();}});play.setEnabled(false);controls.addView(play);controls.addView(button("+10s",v->{NativePlaybackService s=service();if(s!=null)s.seek(position+10000);}));clock=new TextView(this);clock.setTextColor(Color.WHITE);clock.setPadding(10,0,10,0);controls.addView(clock);root.addView(controls);setContentView(root);
 if(service()==null)startPlayback();handler.post(ticker);
 }
 private void startPlayback(){try{Intent i=new Intent(this,NativePlaybackService.class).putExtra("id",id).putExtra("position",position);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}catch(Exception ex){status.setText("Chưa thể khởi động trình phát. Thử lại.");retry.setVisibility(View.VISIBLE);}}
 private Button button(String text,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(action);return b;}
 private static String time(int ms){int t=Math.max(0,ms/1000);return String.format(java.util.Locale.ROOT,"%d:%02d:%02d",t/3600,(t/60)%60,t%60);}
 private void fit(int w,int h){if(w<=0||h<=0)return;stage.post(()->{int sw=stage.getWidth(),sh=stage.getHeight();if(sw<=0||sh<=0)return;float f=Math.min((float)sw/w,(float)sh/h);film.setLayoutParams(new FrameLayout.LayoutParams(Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)),Gravity.CENTER));});}
 @Override public void surfaceCreated(SurfaceHolder h){NativePlaybackService s=service();if(s!=null)s.attach(h);}
 @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int z){}
 @Override public void surfaceDestroyed(SurfaceHolder h){NativePlaybackService s=service();if(s!=null)s.detach(h);}
 @Override protected void onSaveInstanceState(Bundle b){NativePlaybackService s=service();if(s!=null){s.capture();position=s.position;}b.putInt("position",position);super.onSaveInstanceState(b);}
 @Override public void finish(){closing=true;NativePlaybackService s=service();if(s!=null){s.capture();position=s.position;stopService(new Intent(this,NativePlaybackService.class));}setResult(RESULT_OK,new Intent().putExtra("id",id).putExtra("position",position));super.finish();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);NativePlaybackService s=service();if(s!=null&&film!=null)s.detach(film.getHolder());super.onDestroy();}
 static final class RangeSource extends MediaDataSource {
  private static final int BLOCK=512*1024;
  private final URL url; private volatile boolean closed; private volatile VideoRange active; private long total=-1;
  private final LinkedHashMap<Long,byte[]> cache=new LinkedHashMap<Long,byte[]>(3,.75f,true){protected boolean removeEldestEntry(Map.Entry<Long,byte[]> e){return size()>3;}};
  RangeSource(String url){try{this.url=new URL(url);}catch(Exception ex){throw new IllegalArgumentException(ex);}}
  private byte[] chunk(long start)throws IOException{
   if(closed)throw new IOException("Closed");byte[] cached=cache.get(start);if(cached!=null)return cached;
   VideoRange r=new VideoRange(url,start,start+BLOCK-1);active=r;
   try{r.initialize();long size=r.totalBytes();if(total!=-1&&total!=size)throw new IOException("Video changed");total=size;int len=(int)Math.min(BLOCK,size-start);if(len<=0)throw new EOFException();byte[] bytes=new byte[len];for(int off=0;off<len;){int n=r.read(bytes,off,len-off);if(n<=0)throw new EOFException("Incomplete block");off+=n;}cache.put(start,bytes);return bytes;}
   finally{active=null;r.close();}
  }
  @Override public synchronized long getSize()throws IOException{if(total<0)chunk(0);return total;}
  @Override public synchronized int readAt(long offset,byte[] b,int dest,int len)throws IOException{if(closed)throw new IOException("Closed");if(offset<0||dest<0||len<0||len>b.length-dest)throw new IOException("Invalid read");if(len==0)return 0;if(offset>=getSize())return -1;long start=offset-offset%BLOCK;byte[] bytes=chunk(start);int off=(int)(offset-start),n=Math.min(len,bytes.length-off);System.arraycopy(bytes,off,b,dest,n);return n;}
  @Override public void close(){closed=true;VideoRange r=active;if(r!=null)r.close();}
 }
}
