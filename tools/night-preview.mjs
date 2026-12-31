import fs from 'node:fs';
import path from 'node:path';
export const BASE='https://ijwxgnlove.github.io/plottopicfanfiction';
const esc=value=>String(value).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
export function episodePreview({route,title,episode,coverId}){
 if(!/^\/andemcungaudio\/[a-z0-9-]{1,130}\/tap-\d{1,6}$/.test(route)||!Number.isSafeInteger(episode)||episode<1)throw Error('Invalid public episode route');
 const label=String(title||'Ăn đêm cùng Audio').slice(0,240),descriptor='Xem tập '+episode+' trên Ăn đêm cùng Audio · Plot Topic Fanfiction.';
 const canonical=BASE+route,cover=/^[a-f0-9]{64}$/.test(coverId||'')?'https://ptf-ijwxgnlove-api.pages.dev/ptf-media/work/'+coverId:BASE+'/ptf-512.png';
 const href=BASE+'/?ptf-route='+encodeURIComponent(route);
 return `<!doctype html><!-- PTF generated public episode preview --><html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>${esc(label)}</title><link rel="canonical" href="${esc(canonical)}"><meta property="og:title" content="${esc(label)}"><meta property="og:type" content="video.other"><meta property="og:site_name" content="Plot Topic Fanfiction"><meta property="og:url" content="${esc(canonical)}"><meta property="og:description" content="${esc(descriptor)}"><meta property="og:image" content="${esc(cover)}"><meta property="og:image:alt" content="${esc(label)}"><meta name="twitter:card" content="summary_large_image"><meta name="twitter:title" content="${esc(label)}"><meta name="twitter:image" content="${esc(cover)}"><meta name="description" content="${esc(descriptor)}"></head><body style="font:16px system-ui;background:#fff;color:#111;text-align:center;padding:32px;"><a id="open" href="${esc(href)}">Mở video trên PTF</a><script>location.replace(document.getElementById("open").href+location.hash)</script></body></html>`;
}
export function publicEpisodePages(items){
 const rows=items.filter(row=>row&&row.visibility!=='private'&&/^[a-f0-9]{64}$/.test(row.id||'')&&typeof row.title==='string');
 const roots=new Map(rows.filter(row=>!row.series).map(row=>[row.id,row]));
 const normalized=rows.flatMap(row=>{
  if(!row.series)return [row];
  const root=roots.get(row.series);
  if(!root||root.authorId!==row.authorId)return [];
  return [{...row,title:root.title,coverId:root.coverId}]
 });
 const slugs=new Map(),counts=new Map();
 for(const item of normalized){
  const key=item.series||item.id;if(slugs.has(key))continue;
  const slug=item.title.toLowerCase().normalize('NFD').replace(/\p{M}/gu,'').replace(/đ/g,'d').replace(/[^a-z0-9]+/g,'-').slice(0,100).replace(/^-+|-+$/g,'')||'video';
  slugs.set(key,slug);counts.set(slug,(counts.get(slug)||0)+1);
 }
 return normalized.flatMap(item=>{
  const key=item.series||item.id,slug=slugs.get(key),episode=item.episode||1;
  if(!Number.isSafeInteger(episode)||episode<1||episode>999999)return [];
  const route='/andemcungaudio/'+slug+(counts.get(slug)>1?'--'+key.slice(0,12):'')+'/tap-'+episode;
  return [{route,title:item.title,episode,coverId:item.coverId}]
 });
}
// Optional deployment helper: fetch guest catalog (no auth), generate only public routes.
// Run in a network-enabled deployment environment with target directory as argv[2].
if(process.argv[1]?.endsWith("night-preview.mjs")&&process.argv[2]){
 const response=await fetch('https://ptf-ijwxgnlove-api.pages.dev/api/ptf-community',{method:'POST',headers:{'Content-Type':'application/json','X-PTF-Access':'1',Origin:BASE.split('/plottopicfanfiction')[0]},body:JSON.stringify({action:'night'}),signal:AbortSignal.timeout(30000)});
 if(!response.ok)throw Error('Guest catalog unavailable');
 const box=await response.json();if(!Array.isArray(box.items))throw Error('Invalid catalog');
 const target=path.resolve(process.argv[2]),pages=publicEpisodePages(box.items),dir=path.join(target,'andemcungaudio');
 if(fs.existsSync(dir))for(const slug of fs.readdirSync(dir,{withFileTypes:true})){
  if(!slug.isDirectory())continue;const sub=path.join(dir,slug.name);
  for(const episode of fs.readdirSync(sub,{withFileTypes:true})){
   if(!episode.isDirectory())continue;
   const filename=path.join(sub,episode.name,'index.html');
   if(fs.existsSync(filename)&&fs.readFileSync(filename,'utf8').startsWith('<!doctype html><!-- PTF generated public episode preview -->'))fs.unlinkSync(filename);
  }
 }
 for(const page of pages){const folder=path.join(target,page.route.slice(1));fs.mkdirSync(folder,{recursive:true});fs.writeFileSync(path.join(folder,'index.html'),episodePreview(page))}
 console.log('Generated '+pages.length+' public previews');
}
