// PTF 81: preserve real edits; ignore serialization order and explicitly volatile revision metadata.
export const readLimit81=1000;
export const noticeLimit81=300;
const metadataPath=/^(works\/[\w-]+(?:\/chapters\/[\w-]+)?|posts\/[\w-]+|usersPublic\/[\w-]+)$/;
export function canonicalDoc81(path,text){
 if(text===undefined)return undefined;
 const value=JSON.parse(text);
 if(metadataPath.test(path)&&value&&typeof value==='object'&&!Array.isArray(value))delete value.updatedAt;
 const sort=x=>Array.isArray(x)?x.map(sort):x&&typeof x==='object'?Object.fromEntries(Object.keys(x).sort().map(k=>[k,sort(x[k])])):x;
 return JSON.stringify(sort(value));
}
export function classifyDoc81(path,local,remote,baseRaw,baseSemantic,localRaw,remoteRaw,localSemantic,remoteSemantic){
 if(local===undefined&&remote===undefined)return 'equal';
 if(path.startsWith('@read/'))return 'union';
 if(localRaw===remoteRaw||local!==undefined&&remote!==undefined&&localSemantic===remoteSemantic)return 'equal';
 const hasSemantic=baseSemantic!==undefined;
 const left=hasSemantic?localSemantic===baseSemantic:localRaw===baseRaw;
 const right=hasSemantic?remoteSemantic===baseSemantic:remoteRaw===baseRaw;
 if(left&&right)return 'equal';
 if(left)return 'remote';
 if(right)return 'local';
 return 'conflict';
}
export function mergeReadIds81(...lists){
 return [...new Set(lists.flatMap(v=>Array.isArray(v)?v:[]).filter(x=>typeof x==='string'&&x.length>0&&x.length<=350))].slice(-readLimit81);
}
export function normalizeNotices81(list,readIds=[]){
 if(!Array.isArray(list))return [];
 const read=new Set(readIds),byId=new Map();
 for(const n of list){
  if(!n||typeof n.id!=='string'||!n.id||n.id.length>350||typeof n.label!=='string'||typeof n.link!=='string'||!n.link.startsWith('/')||n.link.startsWith('//')||!Number.isFinite(n.time)||n.time<=0||typeof n.read!=='boolean')continue;
  const old=byId.get(n.id);
  if(!old||old.time<=n.time)byId.set(n.id,{...n,read:!!(n.read||old?.read||read.has(n.id))});
  else if(n.read||read.has(n.id))old.read=true;
 }
 return [...byId.values()].sort((a,b)=>b.time-a.time||a.id.localeCompare(b.id)).slice(0,noticeLimit81);
}
export function syncTransient81(err){
 return ['TypeError','TimeoutError','AbortError','NetworkError'].includes(err?.name)||[408,409,425,429,500,502,503,504].includes(err?.status)||/vừa thay đổi|Thiết bị khác vừa lưu|Chưa kết nối được kho riêng|Bản lưu vừa thay đổi/.test(err?.message||'');
}
export function syncDelay81(attempt){return Math.min(120000,4000*2**Math.max(0,Math.min(attempt,5)))}
export function catchupSince81(now,previous){return Math.max(now-7*86400000,Math.min(now,Number(previous)>0?Number(previous):now-86400000))}
