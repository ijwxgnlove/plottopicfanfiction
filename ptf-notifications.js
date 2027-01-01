self.addEventListener('install', (event) => {
  event.waitUntil(self.skipWaiting());
});

self.addEventListener('activate', (event) => {
  event.waitUntil(self.clients.claim());
});

self.addEventListener('message', (event) => {
  if (event.data === 'ptf-web-push-ready') event.ports[0]?.postMessage(true);
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const path = event.notification.data?.path;
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) return;
  const base = new URL(self.registration.scope);
  const target = new URL(path.startsWith(base.pathname) ? path : path.slice(1), base);
  if (target.origin !== base.origin || !target.pathname.startsWith(base.pathname)) return;

  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    const existing = windows.find((client) => client.url === target.href);
    if (existing) return existing.focus();
    return self.clients.openWindow(target.href);
  })());
});

self.addEventListener('push', (event) => {
  let data;
  try { data = event.data?.json(); } catch { data = null; }
  const tag = data?.tag;
  if (typeof tag !== 'string' ||
      !/^(ptf-web-push-test|(dm|channel|chapter):[\w-]{1,128}:[\w-]{1,128}|(follow|post|reply):[\w-]{1,128})$/.test(tag)) return;
  const [kind, id, detail] = tag.split(':');
  const descriptions = {
    'ptf-web-push-test': 'Thông báo thử Web Push từ PTF.',
    dm: 'Bà có tin nhắn riêng mới trên PTF.',
    channel: 'Kênh của bà có tin nhắn mới trên PTF.',
    follow: 'Bà có lượt theo dõi mới trên PTF.',
    reply: 'Bà có phản hồi mới trên PTF.',
    post: 'Tác giả bà theo dõi vừa đăng bài mới.',
    chapter: 'Tác giả bà theo dõi vừa đăng chương mới.',
  };
  const path = kind === 'dm' || kind === 'channel' ? '/tinnhan?' + kind + '=' + encodeURIComponent(id)
    : kind === 'post' ? '/diendan/' + encodeURIComponent(id)
    : kind === 'chapter' ? '/fanfic_' + encodeURIComponent(id) + '?id=' + encodeURIComponent(id) + (detail?'&chap='+encodeURIComponent(detail):'')
    : '/diendan';
  event.waitUntil(self.registration.showNotification('Plot Topic Fanfiction', {
    tag,
    body: descriptions[kind],
    icon: new URL('ptf-192.png', self.registration.scope).href,
    data: { path },
    silent: data.sound === false,
  }));
});

// Fetch only validated, public Night MP4 ranges. Buffer a bounded segment before
// emitting it: retries never duplicate/truncate bytes already delivered.
self.addEventListener('fetch',event=>{
 const req=event.request;
 if(req.method!=='GET'||req.destination!=='video'||req.mode!=='cors')return;
 const url=new URL(req.url);
 if(url.origin!=='https://ptf-ijwxgnlove-visibility.pages.dev'||!/^\/play48\/[0-9a-f]{64}$/.test(url.pathname))return;
 const match=/^bytes=(\d+)-(\d*)$/i.exec(req.headers.get('Range')||'');
 if(!match)return;
 const start=Number(match[1]),last=match[2]?Number(match[2]):Infinity;
 if(!Number.isSafeInteger(start)||!(last===Infinity||Number.isSafeInteger(last))||last-start<8388608)return;
 event.respondWith(streamNight(req,start,last,event.clientId).catch(err=>{
  if(req.signal.aborted)throw err;
  return fetch(req);
 }));
});
async function streamNight(req,start,last,clientId){
 const stride=1024*1024,initial=start===0?512*1024:stride;
 const group=new AbortController();
 const stop=()=>group.abort();
 if(req.signal.aborted)throw Error('cancelled');
 req.signal.addEventListener('abort',stop,{once:true});
 const cleanup=()=>{req.signal.removeEventListener('abort',stop);stop()};
 let total=0,limit=last,next=start;
 const queue=[];
 async function part(lo,hi){
  const local=new AbortController();
  const abort=()=>local.abort();
  if(group.signal.aborted)throw Error('cancelled');
  group.signal.addEventListener('abort',abort,{once:true});
  const timer=setTimeout(abort,18000);
  let reader;
  try{
   const response=await fetch(req.url,{mode:'cors',credentials:'omit',redirect:'error',cache:'no-store',signal:local.signal,headers:{Range:'bytes='+lo+'-'+hi}});
   const range=/^bytes (\d+)-(\d+)\/(\d+)$/.exec(response.headers.get('Content-Range')||'');
   if(!response.body||response.status!==206||!range||+range[1]!==lo||!Number.isSafeInteger(+range[3])||+range[3]<=lo||+range[2]!==Math.min(hi,+range[3]-1)||total&&+range[3]!==total||!/^video\/mp4(?:;|$)/i.test(response.headers.get('Content-Type')||'')){
    response.body?.cancel().catch(()=>{});throw Error('Invalid MP4 range');
   }
   const length=+range[2]-lo+1,data=new Uint8Array(length);
   let offset=0;
   reader=response.body.getReader();
   for(;;){
    const result=await reader.read();
    if(result.done)break;
    if(offset+result.value.byteLength>length)throw Error('oversize MP4 range');
    data.set(result.value,offset);offset+=result.value.byteLength;
   }
   if(offset!==length)throw Error('incomplete MP4 range');
   return {data,total:+range[3],end:+range[2]};
  }finally{
   clearTimeout(timer);group.signal.removeEventListener('abort',abort);
   if(reader)reader.cancel().catch(()=>{});
   local.abort();
  }
 }
 async function retry(lo,hi,attempts=3){
  for(let attempt=0;;attempt++){
   if(group.signal.aborted)throw Error('cancelled');
   try{return await part(lo,hi)}catch(err){
    if(group.signal.aborted||attempt+1>=attempts)throw err;
    await new Promise(resolve=>setTimeout(resolve,400*2**attempt));
   }
  }
 }
 function fill(){
  while(next<=limit&&queue.length<2&&!group.signal.aborted){
   const lo=next,hi=Math.min(lo+stride-1,limit);
   queue.push({lo,hi,promise:retry(lo,hi).catch(()=>null)});
   next=hi+1;
  }
 }
 try{
  const first=await retry(start,Math.min(last,start+initial-1));
  total=first.total;limit=Math.min(last,total-1);next=first.end+1;
  if(total<32000000){cleanup();return fetch(req)}
  let cursor=first.end+1,pendingFirst=first;
  fill();
  if(clientId)self.clients.get(clientId).then(client=>client?.postMessage({kind:'night-buffer-active',url:req.url})).catch(()=>{});
  const stream=new ReadableStream({
   async pull(controller){
    try{
     if(pendingFirst){controller.enqueue(pendingFirst.data);pendingFirst=null;if(cursor>limit){controller.close();cleanup()}return}
     if(cursor>limit){controller.close();cleanup();return}
     const job=queue.shift();
     if(!job||job.lo!==cursor)throw Error('out of order');
     // The consumed job and at most two future segments are bounded to 1 MiB each.
     fill();
     let item=await job.promise;
     if(!item)item=await retry(job.lo,job.hi,2);
     if(group.signal.aborted||item.total!==total||item.end!==job.hi||item.data.length!==job.hi-job.lo+1)throw Error('invalid buffered range');
     controller.enqueue(item.data);cursor=item.end+1;
     if(cursor>limit){controller.close();cleanup()}
    }catch(err){cleanup();controller.error(err)}
   },
   cancel:cleanup
  });
  return new Response(stream,{status:206,headers:{'Content-Type':'video/mp4','Accept-Ranges':'bytes','Content-Length':String(limit-start+1),'Content-Range':'bytes '+start+'-'+limit+'/'+total,'Cache-Control':'private, no-store'}});
 }catch(err){cleanup();throw err}
}

const base51='/plottopicfanfiction/',local51=base51+'trenmay.html',shell51='ptf-shell-51'
self.addEventListener('install',e=>e.waitUntil(caches.open(shell51).then(c=>c.add(new Request(local51,{cache:'reload'})))))
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>/^ptf-shell-(48|49|50)$/.test(k)).map(k=>caches.delete(k))))))
self.addEventListener('fetch',e=>{
 const r=e.request,u=new URL(r.url)
 if(r.mode!=='navigate'||u.origin!==location.origin||!u.pathname.startsWith(base51)||u.pathname.includes('login')||u.pathname.endsWith('.apk'))return
 e.respondWith((async()=>{
  const saved=await caches.match(local51)
  if(saved&&(u.pathname===local51||u.pathname===base51+'offline48.html'||self.navigator.onLine===false&&!u.searchParams.has('reconnect')))return saved
  try{return await fetch(r)}catch(err){if(saved)return saved;throw err}
 })())
})

