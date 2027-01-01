package vn.ptf.reader;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.Locale;

/** Native background polling; Android may defer it during Doze.
 * A device token only gives access to generic notification types, never login or private content. */
public final class PtfNotificationJob extends JobService {
 static final String PREF="ptf-native-notifications";
 static final String API="https://ptf-ijwxgnlove-api.pages.dev/api/ptf-native-notifications93";
 static final String VERSION="https://ijwxgnlove.github.io/plottopicfanfiction/android-version.json";
 static final int JOB=9321;
 static boolean allowed(Context c){
  NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  return (Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED)&&(Build.VERSION.SDK_INT<24||n.areNotificationsEnabled());
 }
 static void channels(Context c){
  if(Build.VERSION.SDK_INT<26)return;
  NotificationManager n=c.getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel("ptf_media93","Ăn đêm · Phát nền",NotificationManager.IMPORTANCE_LOW));
  n.createNotificationChannel(new NotificationChannel("ptf_events93","Thông báo PTF",NotificationManager.IMPORTANCE_DEFAULT));
  n.createNotificationChannel(new NotificationChannel("ptf_updates93","Phiên bản mới",NotificationManager.IMPORTANCE_DEFAULT));
 }
 static String newToken(){
  byte[] b=new byte[32];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder(64);for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
 static void register(Context c,String token,long cursor){
  String old=prefs(c).getString("token","");
  prefs(c).edit().putString("token",token).putLong("cursor",cursor).apply();
  if(!old.isEmpty()&&!old.equals(token))new Thread(()->{try{request(API,new JSONObject().put("op","off").put("token",old));}catch(Exception ignored){}}).start();
 }
 static void clear(Context c){
  String token=prefs(c).getString("token","");
  prefs(c).edit().remove("token").remove("cursor").apply();
  if(!token.isEmpty())new Thread(()->{try{request(API,new JSONObject().put("op","off").put("token",token));}catch(Exception ignored){}}).start();
 }
 static void schedule(Context c){
  if(!allowed(c)||!prefs(c).getBoolean("opt-in",false))return;
  JobScheduler jobs=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
  for(JobInfo j:jobs.getAllPendingJobs())if(j.getId()==JOB)return;
  jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,PtfNotificationJob.class)).setPeriodic(15*60*1000).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
 }
 static void show(Context c,int id,String title,String text){
  if(!allowed(c))return;channels(c);
  PendingIntent launch=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,id==9322?"ptf_updates93":"ptf_events93"):new Notification.Builder(c);
  b.setContentTitle(title).setContentText(text).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentIntent(launch).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE);
  ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id,b.build());
 }
 static JSONObject request(String address,JSONObject data)throws Exception{
  HttpURLConnection h=(HttpURLConnection)new URL(address).openConnection();
  h.setConnectTimeout(12000);h.setReadTimeout(12000);h.setInstanceFollowRedirects(false);h.setUseCaches(false);
  try{
   if(data!=null){h.setRequestMethod("POST");h.setDoOutput(true);h.setRequestProperty("Content-Type","application/json");byte[] body=data.toString().getBytes("UTF-8");h.setFixedLengthStreamingMode(body.length);try(OutputStream o=h.getOutputStream()){o.write(body);}}
   int status=h.getResponseCode();if(status!=200)throw new IOException("HTTP "+status);
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(InputStream in=h.getInputStream()){byte[] buffer=new byte[2048];for(int count;(count=in.read(buffer))!=-1;){if(out.size()+count>65536)throw new IOException("Response too long");out.write(buffer,0,count);}}
   return new JSONObject(out.toString("UTF-8"));
  }finally{h.disconnect();}
 }
 private static boolean newer(String v){
  if(!v.matches("\\d{1,3}\\.\\d{1,3}"))return false;String[] p=v.split("\\.");return Integer.parseInt(p[0])>2||Integer.parseInt(p[0])==2&&Integer.parseInt(p[1])>21;
 }
 private volatile boolean cancelled;
 @Override public boolean onStartJob(JobParameters params){
  cancelled=false;
  if(!allowed(this)||!prefs(this).getBoolean("opt-in",false))return false;
  new Thread(()->{
   try{
    String version=request(VERSION,null).optString("version");
    if(!cancelled&&newer(version)&&!version.equals(prefs(this).getString("last-version",""))){show(this,9322,"Plot Topic Fanfiction","Đã có phiên bản mới "+version+". Mở PTF để cập nhật.");prefs(this).edit().putString("last-version",version).apply();}
   }catch(Exception ignored){}
   String token=prefs(this).getString("token","");
   if(!cancelled&&token.matches("[a-f0-9]{64}"))try{
    long cursor=prefs(this).getLong("cursor",0);
    JSONObject data=request(API,new JSONObject().put("op","poll").put("token",token).put("cursor",cursor));
    if(!cancelled&&token.equals(prefs(this).getString("token",""))){
     JSONArray events=data.optJSONArray("events");
     if(events!=null&&events.length()>0){String kind=events.getJSONObject(events.length()-1).optString("kind");
      String desc=kind.equals("follow")?"Bà có lượt theo dõi mới.":kind.equals("reply")?"Bà có phản hồi mới.":kind.equals("chapter")?"Tác giả bà theo dõi vừa đăng chương mới.":kind.equals("post")?"Tác giả bà theo dõi vừa đăng bài mới.":"Bà có thông báo mới.";
      if(events.length()>1)desc="Bà có "+events.length()+" thông báo mới trên PTF.";
      show(this,9323,"Plot Topic Fanfiction",desc);
     }
     prefs(this).edit().putLong("cursor",Math.max(cursor,data.optLong("cursor",cursor))).apply();
    }
   }catch(Exception ignored){}
   if(!cancelled)jobFinished(params,false);
  },"ptf-notify-poll").start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){cancelled=true;return true;}
}
