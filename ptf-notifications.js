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
      !/^(ptf-web-push-test|(dm|channel|chapter):[\w-]{1,128}:[\w-]{1,128}|(follow|post):[\w-]{1,128})$/.test(tag)) return;
  const [kind, id] = tag.split(':');
  const descriptions = {
    'ptf-web-push-test': 'Thông báo thử Web Push từ PTF.',
    dm: 'Bà có tin nhắn riêng mới trên PTF.',
    channel: 'Kênh của bà có tin nhắn mới trên PTF.',
    follow: 'Bà có lượt theo dõi mới trên PTF.',
    post: 'Tác giả bà theo dõi vừa đăng bài mới.',
    chapter: 'Tác giả bà theo dõi vừa đăng chương mới.',
  };
  const path = kind === 'dm' || kind === 'channel' ? '/tinnhan?' + kind + '=' + encodeURIComponent(id)
    : kind === 'post' ? '/diendan/' + encodeURIComponent(id)
    : kind === 'chapter' ? '/fanfic_' + encodeURIComponent(id) + '?id=' + encodeURIComponent(id)
    : '/diendan';
  event.waitUntil(self.registration.showNotification('Plot Topic Fanfiction', {
    tag,
    body: descriptions[kind],
    icon: new URL('ptf-192.png', self.registration.scope).href,
    data: { path },
    silent: data.sound === false,
  }));
});

// Stream large MP4 responses in order. Keep only two future requests in flight.
self.addEventListener('fetch',event=>{
 const req=event.request
 if(req.method!=='GET'||req.destination!=='video'||req.mode!=='cors')return
 const url=new URL(req.url)
 if(url.origin!=='https://ptf-ijwxgnlove-api.pages.dev'||!/^\/ptf-media\/work\/[0-9a-f]{64}$/.test(url.pathname))return
 const match=/^bytes=(\d+)-(\d*)$/i.exec(req.headers.get('Range')||'')
 if(!match)return
 const start=Number(match[1]),last=match[2]?Number(match[2]):Infinity
 if(!Number.isSafeInteger(start)||last-start<8388608)return
 event.respondWith(streamNight(req,start,last,event.clientId).catch(()=>fetch(req)))
})
async function streamNight(req,start,last,clientId){
 const stride=2*1024*1024
 const group=new AbortController()
 const stop=()=>group.abort()
 if(req.signal.aborted)throw Error('cancelled')
 req.signal.addEventListener('abort',stop,{once:true})
 function cleanup(){req.signal.removeEventListener('abort',stop);stop()}
 let total,limit=last,next=start,reader=null,cursor=start,end=0,retries=0
 const queue=[]
 async function part(lo,hi){
  const r=await fetch(req.url,{mode:'cors',credentials:'omit',redirect:'error',cache:'no-store',signal:group.signal,headers:{Range:'bytes='+lo+'-'+hi}})
  const m=/^bytes (\d+)-(\d+)\/(\d+)$/.exec(r.headers.get('Content-Range')||'')
  if(!r.body||r.status!==206||!m||+m[1]!==lo||+m[2]!==Math.min(hi,+m[3]-1)||total&&+m[3]!==total||!/^video\/mp4/i.test(r.headers.get('Content-Type')||'')){
   r.body?.cancel().catch(()=>{});throw Error('Invalid MP4 range')
  }
  return {body:r.body,end:+m[2],size:+m[3]}
 }
 // Drain future bodies immediately. Merely resolving fetch() only gets headers.
 async function warm(lo,hi){
  const item=await part(lo,hi)
  if(total&&item.size!==total){await item.body.cancel();throw Error('size changed')}
  const data=await new Response(item.body).arrayBuffer()
  if(data.byteLength!==hi-lo+1)throw Error('incomplete')
  return {size:item.size,body:new ReadableStream({start(c){c.enqueue(new Uint8Array(data));c.close()}})}
 }
 function fill(){
  while(next<=limit&&queue.length<2){
   const hi=Math.min(next+stride-1,limit)
   queue.push(warm(next,hi).catch(()=>null))
   next=hi+1
  }
 }
 try{
  const firstRequest=part(start,Math.min(last,start+stride-1))
  // On distant seeks start all three ranges together, including before TTFB.
  const distant=start>stride && last-start>=3*stride
  if(distant){next=start+stride;fill()}
  const first=await firstRequest
  total=first.size;limit=Math.min(total-1,last)
  if(!distant)next=first.end+1
  end=first.end
  if(distant&&limit-start>=3*stride){
   // Prime once at the new position. No pause()/play() cycle.
   const initial=await new Response(first.body).arrayBuffer()
   if(initial.byteLength!==stride)reader=(await part(start,end)).body.getReader();else
   reader=new Response(initial).body.getReader()
  }else reader=first.body.getReader()
  if(total<32000000){cleanup();return fetch(req)}
  fill()
  if(clientId)self.clients.get(clientId).then(client=>client?.postMessage({kind:"night-buffer-active",url:req.url})).catch(()=>{})
  const stream=new ReadableStream({
   async pull(controller){
    try{
     while(cursor<=limit){
      if(!reader){
       end=Math.min(cursor+stride-1,limit)
       const pending=queue.shift()
       fill()
       const item=await pending
       if(group.signal.aborted)throw Error('cancelled')
       reader=(item&&item.size===total?item:await part(cursor,end)).body.getReader()
       retries=0
      }
      let result
      try{result=await reader.read()}catch{result={done:true}}
      if(group.signal.aborted)throw Error('cancelled')
      if(result.done){
       if(++retries>2)throw Error('short read')
       reader=(await part(cursor,end)).body.getReader()
       continue
      }
      if(cursor+result.value.length>end+1)throw Error('overflow')
      cursor+=result.value.length
      controller.enqueue(result.value)
      if(cursor>end)reader=null
      if(cursor>limit){controller.close();cleanup()}
      return
     }
    }catch(e){cleanup();controller.error(e)}
   },
   cancel:cleanup
  })
  return new Response(stream,{status:206,headers:{'Content-Type':'video/mp4','Accept-Ranges':'bytes','Content-Length':String(limit-start+1),'Content-Range':'bytes '+start+'-'+limit+'/'+total,'Cache-Control':'private, no-store'}})
 }catch(e){cleanup();throw e}
}
