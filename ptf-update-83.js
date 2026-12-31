// Version detection is based on the loaded bundle, not a previous release constant.
export function webRelease83(value){
 const match=String(value||'').match(/(?:^|\/)player-(\d+)\.js(?:[?#].*)?$/);
 return match?Number(match[1]):0;
}
export function liveRelease83(html){
 const match=String(html||'').match(/(?:data-ptf-player-src|src)\s*=\s*["'](\/plottopicfanfiction\/player-\d+\.js)["']/);
 return match?webRelease83(match[1]):0;
}
export function nativeVersion83(ua){
 return String(ua||'').match(/\bPTFMobile\/(\d+(?:\.\d+){1,3})\b/)?.[1]||'';
}
export function compareVersion83(a,b){
 if(!/^\d+(?:\.\d+)+$/.test(a)||!/^\d+(?:\.\d+)+$/.test(b))return null;
 const x=a.split('.').map(Number),y=b.split('.').map(Number);
 for(let i=0;i<Math.max(x.length,y.length);i++){const d=(x[i]||0)-(y[i]||0);if(d)return Math.sign(d)}
 return 0;
}
export function nativeAtLeast83(ua,major,minor){
 const c=compareVersion83(nativeVersion83(ua),major+'.'+minor);
 return c!==null&&c>=0;
}
export function bindingDecision83(config,binding,owner,explicit){
 if(!owner||config&&config.owner!==owner)return 'mismatch';
 if(config)return 'resume';
 if(binding?.owner===owner&&binding.accepted===true)return 'resume';
 if(binding?.owner===owner&&binding.accepted===false&&!explicit)return 'paused';
 if(binding&&binding.owner!==owner&&!explicit)return 'mismatch';
 return 'confirm';
}
