// Acknowledgement is independent for each account, website release and APK version.
export function entryKey87(storage,web,ua){
 let uid='guest';
 try{const slot=storage.getItem('ptf-browser-account-slot')||'0',account=JSON.parse(storage.getItem('ptf.session.'+slot)||'null');if(typeof account?.uid==='string'&&account.until>Date.now())uid=encodeURIComponent(account.uid)}catch{}
 const app=String(ua||'').match(/\bPTFMobile\/(\d+(?:\.\d+){1,3})\b/)?.[1]||'web';
 return 'ptf.entry87.'+uid+'.'+web+'.'+app
}
export function entryAccepted87(storage,key){try{return storage.getItem(key)==='1'}catch{return false}}
export function rememberEntry87(storage,key){try{storage.setItem(key,'1')}catch{}}
export const warning87='Các fanfic ở đây hoàn toàn hư cấu, được viết với mục đích giải trí và phục vụ trí tưởng tượng của tác giả, không thể hiện tam quan của tác giả hay người đọc. Các tình tiết, thiết lập nhân vật, mối quan hệ và sự kiện trong truyện không phản ánh đời thật của bất kỳ cá nhân nào được lấy cảm hứng. Truyện có yếu tố OOC, và một số chủ đề dành cho độc giả trưởng thành, một vài tác phẩm không phù hợp cho trẻ vị thành niên và học sinh đang thi cử. ୨ৎ'
