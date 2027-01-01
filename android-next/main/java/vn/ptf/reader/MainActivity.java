package vn.ptf.reader;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import org.json.*;
import android.os.Bundle;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.view.View;
import android.webkit.*;
import android.widget.*;

public class MainActivity extends Activity {
 private static final String HOME="https://ijwxgnlove.github.io/plottopicfanfiction/";
 private WebView web;
 private String pendingCode;
 private boolean loaded, delivering, nativeVideo;
 private boolean visibleForMedia, permissionForAccount, accountSetup;
 private WebMessagePort notifyPort;
 private int loginAttempt;
 private int priorOrientation;
 private Button retry;
 private void captureLogin(Intent intent){
  Uri data=intent.getData();
  if(Intent.ACTION_VIEW.equals(intent.getAction()) && data!=null && data.toString().matches("ptfmobilev2://login/[a-f0-9]{64}")){
   pendingCode=data.getLastPathSegment();
   loginAttempt=0;
   deliverLogin();
  }
 }
 private void deliverLogin(){
  if(!loaded||delivering||pendingCode==null||web==null||web.getUrl()==null||!web.getUrl().startsWith(HOME))return;
  final String code=pendingCode;
  delivering=true;
  web.evaluateJavascript("(function(){if(location.origin==='https://ijwxgnlove.github.io'&&location.pathname.startsWith('/plottopicfanfiction/')&&typeof window.ptfReturn==='function'&&window.ptfReturn!==window.ptfLoginStub83){window.ptfReturn('"+code+"');return true}return false})()",result->{
   delivering=false;
   if(!code.equals(pendingCode))return;
   if("true".equals(result)){pendingCode=null;if(getIntent()!=null)getIntent().setData(null);return;}
   if(++loginAttempt<=60)web.postDelayed(()->deliverLogin(),500);
  });
 }
 @Override protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);setIntent(intent);captureLogin(intent);
 }
 private void immersive(boolean on){
  getWindow().getDecorView().setSystemUiVisibility(on?
   View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN:View.SYSTEM_UI_FLAG_VISIBLE);
  container.setKeepScreenOn(on);
  container.requestApplyInsets();
 }
 @Override public void onWindowFocusChanged(boolean focus){
  super.onWindowFocusChanged(focus);
  if(focus&&movie!=null) immersive(true);
 }
 private FrameLayout container;
 private View movie;
 private WebChromeClient.CustomViewCallback finishMovie;
 private ValueCallback<Uri[]> picker;
 private void external(Uri uri){
  if(!"https".equals(uri.getScheme()))return;
  try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
  catch(ActivityNotFoundException e){Toast.makeText(this,"Không mở được liên kết",Toast.LENGTH_SHORT).show();}
 }
 private void endMovie(){
  if(movie==null)return;
  container.removeView(movie);movie=null;web.setVisibility(View.VISIBLE);
  immersive(false);
  setRequestedOrientation(priorOrientation);
  finishMovie.onCustomViewHidden();
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  container=new FrameLayout(this);
  web=new WebView(this);
  container.addView(web,-1,-1);
  setContentView(container);
  container.setOnApplyWindowInsetsListener((v,i)->{
   if(movie!=null)v.setPadding(0,0,0,0);else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   return i.consumeSystemWindowInsets();
  });
  WebSettings settings=web.getSettings();
  settings.setJavaScriptEnabled(true);
  settings.setDomStorageEnabled(true);
  settings.setMediaPlaybackRequiresUserGesture(false);
  settings.setUserAgentString(settings.getUserAgentString()+" PTFMobile/2.22 PTFNext");
  settings.setAllowFileAccess(false);
  settings.setAllowContentAccess(false);
  settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest req){if(req.getUrl().toString().equals(HOME+"trenmay.html"))try{return new WebResourceResponse("text/html","UTF-8",getAssets().open("trenmay.html"));}catch(java.io.IOException e){}return VideoRange.open(req);}
   @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){
    loaded=false;
    if(retry!=null)retry.setVisibility(View.GONE);
   }
   @Override public void onPageFinished(WebView view,String url){loaded=true;deliverLogin();if(url.startsWith(HOME))maybePromptNotifications();}
   @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError err){
    String url=req.getUrl().toString();
    if(!req.isForMainFrame()||!url.startsWith(HOME)||err.getErrorCode()==ERROR_FAILED_SSL_HANDSHAKE)return;
    if(!url.equals(HOME+"trenmay.html")&&(err.getErrorCode()==ERROR_HOST_LOOKUP||err.getErrorCode()==ERROR_CONNECT||err.getErrorCode()==ERROR_TIMEOUT)){web.post(()->web.loadUrl(HOME+"trenmay.html"));return;}
    if(retry==null){
     retry=new Button(MainActivity.this);
     retry.setText("Chưa kết nối được · Thử lại");
     container.addView(retry,new FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER));
    }
    retry.setVisibility(View.VISIBLE);
    retry.setOnClickListener(v->web.loadUrl(url));
   }
   private boolean route(String url){
    if(url.equals(HOME+"ptf-exit.html")&&web.getUrl()!=null&&web.getUrl().startsWith(HOME)){finishAndRemoveTask();return true;}
    if(url.startsWith(HOME)&&!"/plottopicfanfiction/android-login.html".equals(Uri.parse(url).getPath())&&!Uri.parse(url).getPath().endsWith(".apk"))return false;
    external(Uri.parse(url));return true;
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return route(url);}
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
    return req.isForMainFrame()&&route(req.getUrl().toString());
   }
  });
  web.setDownloadListener((url,agent,disposition,type,length)->external(Uri.parse(url)));
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onConsoleMessage(ConsoleMessage c){
    if(web.getUrl()==null||!web.getUrl().startsWith(HOME)||!c.sourceId().startsWith(HOME+"player-"))return false;
    String m=c.message();
    if(m.matches("night-native:[0-9a-f]{64}:[0-9]{1,9}")&&!nativeVideo){
     String[] args=m.split(":");nativeVideo=true;source=null;mediaUrl=null;
     web.evaluateJavascript("window.nightPause?.()",null);
     Intent launch=new Intent(MainActivity.this,NativeVideoActivity.class).putExtra("id",args[1]).putExtra("position",Integer.parseInt(args[2]));
     startActivityForResult(launch,84);return true;
    }
    if(m.equals("night-wide"))setRequestedOrientation(0);
    if(m.equals("night-normal"))setRequestedOrientation(-1);
    if(m.equals("ptf-notify-setup93")){accountSetup=true;PtfNotificationJob.prefs(MainActivity.this).edit().putBoolean("opt-in",true).apply();ensureNotifications(true);return true;}
    if(m.equals("ptf-notify-connect93")){if(PtfNotificationJob.allowed(MainActivity.this)&&PtfNotificationJob.prefs(MainActivity.this).getBoolean("opt-in",false)&&PtfNotificationJob.prefs(MainActivity.this).getString("token","").isEmpty())openNotificationPort();return true;}
    if(m.equals("ptf-notify-test93")){if(PtfNotificationJob.allowed(MainActivity.this))PtfNotificationJob.show(MainActivity.this,93,"Thông báo thử từ PTF","Đã bật thông báo trên thiết bị.");else ensureNotifications(false);return true;}
    if(m.equals("ptf-notify-clear93")){PtfNotificationJob.clear(MainActivity.this);return true;}
    if(m.equals("ptf-notify-settings93")){accountSetup=false;ensureNotifications(false);return true;}
    if(m.equals("night-off")){
     if(visibleForMedia&&!leaving){source=null;mediaUrl=null;stopService(new Intent(MainActivity.this,ListenerService.class));}
     return true;
    }
    if(m.matches("night-play:[0-9a-f]{64}:[0-9]{1,9}")){
     String[] args=m.split(":");String id=args[1];pos=Integer.parseInt(args[2]);
     if(!id.equals(source)){source=id;mediaUrl=null;}
     if(visibleForMedia&&!leaving){
      if(mediaUrl==null)web.evaluateJavascript("window.ptfSource?.()",result->{
       if(!id.equals(source)||result==null)return;
       try{Object value=new JSONTokener(result).nextValue();if(value instanceof String&&validMedia(id,(String)value))mediaUrl=(String)value;}catch(Exception ignored){}
       if(mediaUrl!=null&&visibleForMedia&&!leaving)armMedia();
      });
      else if(ListenerService.running==null)armMedia();
     }
     return true;
    }
    return true;
   }
   @Override public void onShowCustomView(View v,CustomViewCallback cb){
    if(movie!=null){cb.onCustomViewHidden();return;}
    movie=v;finishMovie=cb;web.setVisibility(View.GONE);container.addView(v,-1,-1);
    priorOrientation=getRequestedOrientation();
    immersive(true);
    setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
   }
   @Override public void onHideCustomView(){endMovie();}
   @Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> result,FileChooserParams params){
    if(picker!=null)picker.onReceiveValue(null);
    picker=result;
    try{
     Intent intent=params.createIntent();
     String accept=android.text.TextUtils.join(",",params.getAcceptTypes()).toLowerCase(java.util.Locale.ROOT);
     if(accept.contains("quicktime")||accept.contains(".mov")){
      intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     }else if(accept.matches("(\\.mp4,?)?(video/mp4)?")&&!accept.isEmpty()||accept.matches("(\\.mp3,?)?(audio/mpeg)?")&&!accept.isEmpty()){
      intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
       .setType(accept.contains("mp4")?"video/mp4":"audio/mpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     }
     startActivityForResult(intent,42);
    }
    catch(ActivityNotFoundException e){picker=null;result.onReceiveValue(null);}
    return true;
   }
  });
  PtfNotificationJob.channels(this);
  captureLogin(getIntent());
  if(pendingCode!=null||state==null||web.restoreState(state)==null){
   android.net.ConnectivityManager net=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
   web.loadUrl(HOME+(net!=null&&net.getActiveNetwork()==null?"trenmay.html":"?ptfapp=android"));
  }
 }
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==84){nativeVideo=false;source=null;mediaUrl=null;if(result==RESULT_OK&&data!=null){String id=data.getStringExtra("id");int ms=data.getIntExtra("position",0);if(id!=null&&id.matches("[0-9a-f]{64}")&&ms>=0&&web.getUrl()!=null&&web.getUrl().startsWith(HOME))web.evaluateJavascript("window.ptfNativeReturn84?.('"+id+"',"+ms+")",null);}}
  if(code==42&&picker!=null){
   Uri[] files=WebChromeClient.FileChooserParams.parseResult(result,data);
   if(files!=null)for(Uri uri:files)if(!"content".equals(uri.getScheme())){files=null;break;}
   picker.onReceiveValue(files);picker=null;
  }
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);web.saveState(b);}
 @Override public void onBackPressed(){if(movie!=null)endMovie();else if(web.canGoBack())web.goBack();else super.onBackPressed();}
 private boolean leaving;
 private String source,mediaUrl;
 private int pos;
 private boolean validMedia(String id,String url){
  if(id==null||url==null||!id.matches("[0-9a-f]{64}"))return false;
  String prefix="https://ptf-ijwxgnlove-visibility.pages.dev/media/"+id+"/";
  return url.equals("https://ptf-ijwxgnlove-api.pages.dev/ptf-media/work/"+id)||url.equals(VideoRange.UPSTREAM+id)||url.equals(VideoRange.PREFIX+id)||(url.startsWith(prefix)&&url.substring(prefix.length()).matches("[a-f0-9]{64}"));
 }
 private void startMedia(String op){
  if(!validMedia(source,mediaUrl))return;
  Intent intent=new Intent(this,ListenerService.class).setAction(op).putExtra("id",source).putExtra("url",mediaUrl).putExtra("position",pos);
  try{if(Build.VERSION.SDK_INT>=26)startForegroundService(intent);else startService(intent);}catch(RuntimeException ignored){}
 }
 private void armMedia(){startMedia("arm");}
 private void handoffMedia(){
  if(nativeVideo||isChangingConfigurations()||isFinishing()||!validMedia(source,mediaUrl))return;
  // Arm begins from a playback event while the activity is still foreground;
  // do not depend on starting a foreground service after onStop.
  startMedia("handoff");
  if(web.getUrl()!=null&&web.getUrl().startsWith(HOME))web.evaluateJavascript("window.nightPause?.()",null);
 }
 @Override protected void onResume(){
  super.onResume();
  visibleForMedia=true;leaving=false;loginAttempt=0;deliverLogin();
  if(web!=null&&web.getUrl()!=null&&web.getUrl().startsWith(HOME)){
   web.evaluateJavascript("window.dispatchEvent(new Event('focus'))",null);
   if(ListenerService.media!=null&&ListenerService.handedOff){
    ListenerService.capture();String id=ListenerService.media;int saved=ListenerService.position;boolean play=ListenerService.requested;
    ListenerService.requested=false;ListenerService.handedOff=false;stopService(new Intent(this,ListenerService.class));
    source=null;mediaUrl=null;ListenerService.media=null;ListenerService.url=null;
    web.evaluateJavascript("window.nightReturn?.('"+id+"',"+saved+","+play+")",null);
   }
  }
  if(PtfNotificationJob.allowed(this))PtfNotificationJob.schedule(this);
 }
 @Override protected void onStop(){visibleForMedia=false;super.onStop();}
 private void maybePromptNotifications(){
  if(isFinishing()||getPreferences(0).getString("notified-version","").equals("2.22"))return;
  getPreferences(0).edit().putString("notified-version","2.22").apply();
  web.postDelayed(()->{
   if(isFinishing()||!visibleForMedia)return;
   new AlertDialog.Builder(this).setTitle("Bật thông báo?").setIcon(getApplicationInfo().icon)
    .setMessage("Cho phép và kết nối thông báo để nhận phiên bản mới, bài đăng, chương mới, phản hồi và lượt theo dõi của PTF.")
    .setPositiveButton("Bật và kết nối",(dialog,which)->{
     PtfNotificationJob.prefs(this).edit().putBoolean("opt-in",true).apply();ensureNotifications(true);
    }).setNegativeButton("Để sau",(dialog,which)->{
     PtfNotificationJob.prefs(this).edit().putBoolean("opt-in",false).apply();PtfNotificationJob.clear(this);
     ((android.app.job.JobScheduler)getSystemService(JOB_SCHEDULER_SERVICE)).cancel(PtfNotificationJob.JOB);
    }).setCancelable(false).show();
  },4500);
 }
 private void ensureNotifications(boolean forAccount){
  permissionForAccount=forAccount;
  if(PtfNotificationJob.allowed(this)){
   PtfNotificationJob.schedule(this);
   if(forAccount)openNotificationPort();
   else Toast.makeText(this,"Quyền thông báo đã bật",Toast.LENGTH_SHORT).show();
   return;
  }
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED&&!getPreferences(0).getBoolean("asked-notify",false)){
   getPreferences(0).edit().putBoolean("asked-notify",true).apply();
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},93);
  }else{
   Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
   try{startActivity(i);}catch(Exception ex){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
   web.evaluateJavascript("window.dispatchEvent(new CustomEvent('ptf-native-notification93',{detail:'Bật Cho phép thông báo trong Cài đặt, rồi bấm Bật thông báo lại.'}))",null);
  }
 }
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults);
  if(requestCode==93&&PtfNotificationJob.allowed(this)){
   PtfNotificationJob.schedule(this);
   if(permissionForAccount)openNotificationPort();
  }else if(requestCode==93)web.evaluateJavascript("window.dispatchEvent(new CustomEvent('ptf-native-notification93',{detail:'Chưa cấp quyền thông báo.'}))",null);
 }
 private void openNotificationPort(){
  if(web==null||web.getUrl()==null||!web.getUrl().startsWith(HOME)||!PtfNotificationJob.allowed(this)||!PtfNotificationJob.prefs(this).getBoolean("opt-in",false))return;
  if(notifyPort!=null)try{notifyPort.close();}catch(Exception ignored){}
  WebMessagePort[] ports=web.createWebMessageChannel();notifyPort=ports[0];
  final String token=PtfNotificationJob.newToken();
  notifyPort.setWebMessageCallback(new WebMessagePort.WebMessageCallback(){@Override public void onMessage(WebMessagePort port,WebMessage message){
   if(web.getUrl()==null||!web.getUrl().startsWith(HOME))return;
   try{JSONObject info=new JSONObject(message.getData());if(info.optBoolean("enabled")&&info.optLong("cursor",-1)>=0){PtfNotificationJob.register(MainActivity.this,token,info.getLong("cursor"));PtfNotificationJob.schedule(MainActivity.this);}}catch(Exception ignored){}
  }});
  // Token goes only to the exact trusted origin over a private WebMessagePort.
  try{web.postWebMessage(new WebMessage("ptf-notification-port93:"+token,new WebMessagePort[]{ports[1]}),Uri.parse("https://ijwxgnlove.github.io"));}catch(Exception ignored){}
 }
 private void syncLauncherTheme(){
  if(web==null||web.getUrl()==null||!web.getUrl().startsWith(HOME))return;
  web.evaluateJavascript("document.documentElement.dataset.festival||'basic'",value->{
   if(!("\"basic\"".equals(value)||"\"blue\"".equals(value)||"\"tet\"".equals(value)))return;
   String target="\"blue\"".equals(value)?"Blue":"\"tet\"".equals(value)?"Tet":"Basic";
   android.content.pm.PackageManager pm=getPackageManager();
   try{
    for(String name:new String[]{target,"Basic","Blue","Tet"}){
     android.content.ComponentName c=new android.content.ComponentName(this,"vn.ptf.reader.Icon"+name);
     int state=pm.getComponentEnabledSetting(c);
     boolean enabled=state==1||(state==0&&name.equals("Basic"));
     if(enabled!=name.equals(target))pm.setComponentEnabledSetting(c,enabled?2:1,android.content.pm.PackageManager.DONT_KILL_APP);
    }
   }catch(IllegalArgumentException|SecurityException ignored){}
  });
 }
 @Override protected void onPause(){
  syncLauncherTheme();leaving=true;
  if(visibleForMedia&&!nativeVideo&&!isChangingConfigurations()&&!isFinishing()&&source!=null&&mediaUrl!=null)handoffMedia();
  visibleForMedia=false;CookieManager.getInstance().flush();super.onPause();
 }
 @Override protected void onDestroy(){if(notifyPort!=null)try{notifyPort.close();}catch(Exception ignored){}if(picker!=null)picker.onReceiveValue(null);picker=null;endMovie();container.removeAllViews();web.destroy();super.onDestroy();}
}
