package vn.ptf.reader;

import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Streams only free/public video through the server's public play48 gate.
 * A chunk is validated and fully received before emission. A retry cannot
 * duplicate bytes already delivered, and seeking opens a new byte range. */
final class VideoRange extends InputStream {
 static final String PREFIX="https://ijwxgnlove.github.io/plottopicfanfiction/android-video/";
 static final String UPSTREAM="https://ptf-ijwxgnlove-visibility.pages.dev/play48/";
 static final int FIRST=256*1024, BLOCK=1024*1024;
 private static final Pattern RANGE=Pattern.compile("^bytes=(\\d*)-(\\d*)$");
 private static final Pattern HEADER=Pattern.compile("^bytes (\\d+)-(\\d+)/(\\d+)$");
 private final URL target;
 private volatile HttpURLConnection currentConnection;
 private volatile boolean closed;
 private long offset,end,total;
 private byte[] chunk;
 private int position;
 private boolean first=true;
 private volatile java.util.concurrent.FutureTask<Part> queued;
 private long queuedOffset=-1;
 VideoRange(URL url,long start,long last){target=url;offset=start;end=last;}
 static final class Part {
  final byte[] bytes;final long total;
  Part(byte[] bytes,long total){this.bytes=bytes;this.total=total;}
 }
 private Part fetchPart(long lo,long hi)throws IOException {
  if(closed)throw new IOException("Closed");
  HttpURLConnection h=(HttpURLConnection)target.openConnection();
  currentConnection=h;
  try{
   h.setInstanceFollowRedirects(false);
   h.setUseCaches(false);
   h.setConnectTimeout(8000);h.setReadTimeout(14000);
   h.setRequestProperty("Accept-Encoding","identity");
   h.setRequestProperty("Range","bytes="+lo+"-"+hi);
   if(h.getResponseCode()!=206)throw new IOException("Range rejected");
   Matcher m=HEADER.matcher(String.valueOf(h.getHeaderField("Content-Range")));
   String type=h.getContentType();
   if(!m.matches()||type==null||!type.toLowerCase(Locale.ROOT).startsWith("video/mp4"))throw new IOException("Invalid content");
   long start=Long.parseLong(m.group(1)),last=Long.parseLong(m.group(2)),size=Long.parseLong(m.group(3));
   if(start!=lo||size<=lo||last!=Math.min(hi,size-1)||total!=0&&size!=total)throw new IOException("Invalid range");
   int length=(int)(last-start+1);
   if(length<=0||length>BLOCK)throw new IOException("Invalid length");
   byte[] bytes=new byte[length];
   try(InputStream in=h.getInputStream()){
    for(int read=0;read<length;){
     if(closed)throw new IOException("Closed");
     int n=in.read(bytes,read,length-read);
     if(n<0)throw new EOFException("Incomplete range");
     if(n>0)read+=n;
    }
   }
   return new Part(bytes,size);
  }catch(NumberFormatException e){throw new IOException("Invalid range",e);}
  finally {currentConnection=null;h.disconnect();}
 }
 private Part retry(long lo,long hi)throws IOException{
  IOException error=null;
  for(int attempt=0;attempt<3&&!closed;attempt++){
   try{return fetchPart(lo,hi);}
   catch(IOException e){error=e;if(attempt<2&&!closed)try{Thread.sleep(250L*(attempt+1));}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IOException(interrupted);}}
  }
  throw error==null?new IOException("Closed"):error;
 }
 long totalBytes(){return total;}
 void initialize()throws IOException {next();}
 void suffix(long bytes)throws IOException {
  Part probe=retry(0,0); total=probe.total;
  offset=Math.max(0,total-bytes); end=total-1;next();
 }
 private void next()throws IOException{
  if(closed||offset>end)throw new IOException("Closed or out of range");
  int block=first?FIRST:BLOCK;first=false;
  Part part;java.util.concurrent.FutureTask<Part> task=queued;
  if(task!=null&&queuedOffset==offset){try{part=task.get();}catch(Exception e){if(closed)throw new IOException("Closed",e);part=retry(offset,Math.min(end,offset+block-1));}}
  else part=retry(offset,Math.min(end,offset+block-1));
  queued=null;queuedOffset=-1;total=part.total;end=Math.min(end,total-1);chunk=part.bytes;position=0;
  long nextOffset=offset+chunk.length;
  if(nextOffset<=end&&!closed){final long last=Math.min(end,nextOffset+BLOCK-1);queuedOffset=nextOffset;java.util.concurrent.FutureTask<Part> work=new java.util.concurrent.FutureTask<>(()->retry(nextOffset,last));queued=work;Thread prefetch=new Thread(work,"ptf-video-prefetch");prefetch.setDaemon(true);prefetch.start();}
 }
 @Override public int read()throws IOException{
  byte[] b=new byte[1];int n=read(b,0,1);return n<0?-1:b[0]&255;
 }
 @Override public int read(byte[] b,int start,int len)throws IOException{
  if(b==null)throw new NullPointerException();
  if(start<0||len<0||len>b.length-start)throw new IndexOutOfBoundsException();
  if(len==0)return 0;
  if(closed||offset>end)return -1;
  if(chunk==null||position>=chunk.length)next();
  int count=Math.min(len,chunk.length-position);
  System.arraycopy(chunk,position,b,start,count);position+=count;offset+=count;
  return count;
 }
 @Override public void close(){closed=true;java.util.concurrent.FutureTask<Part> task=queued;if(task!=null)task.cancel(true);HttpURLConnection h=currentConnection;if(h!=null)h.disconnect();}
 static WebResourceResponse open(WebResourceRequest req){
  String path=req.getUrl().toString();
  if(req.isForMainFrame()||!"GET".equals(req.getMethod())||!path.startsWith(PREFIX))return null;
  String id=path.substring(PREFIX.length());
  if(!id.matches("[0-9a-f]{64}"))return null;
  VideoRange stream=null;
  try{
   String range=null;
   for(Map.Entry<String,String> pair:req.getRequestHeaders().entrySet())if("Range".equalsIgnoreCase(pair.getKey()))range=pair.getValue();
   Matcher m=RANGE.matcher(range==null?"bytes=0-":range);
   if(!m.matches()||m.group(1).isEmpty()&&m.group(2).isEmpty())throw new IOException("Bad range");
   boolean suffix=m.group(1).isEmpty();
   long start=suffix?0:Long.parseLong(m.group(1)),end=suffix||m.group(2).isEmpty()?Long.MAX_VALUE:Long.parseLong(m.group(2));
   if(start>end||start>Long.MAX_VALUE-BLOCK)throw new IOException("Bad range");
   stream=new VideoRange(new URL(UPSTREAM+id),start,end);
   if(suffix){long count=Long.parseLong(m.group(2));if(count<=0)throw new IOException("Bad suffix");stream.suffix(count);start=stream.offset;}else stream.initialize();
   Map<String,String> headers=new HashMap<>();
   headers.put("Cache-Control","no-store");headers.put("Accept-Ranges","bytes");
   headers.put("Content-Length",String.valueOf(stream.end-start+1));
   if(range!=null)headers.put("Content-Range","bytes "+start+"-"+stream.end+"/"+stream.total);
   return new WebResourceResponse("video/mp4",null,range==null?200:206,range==null?"OK":"Partial Content",headers,stream);
  }catch(Exception e){
   if(stream!=null)stream.close();
   return new WebResourceResponse("text/plain","UTF-8",502,"Unavailable",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
  }
 }
}
