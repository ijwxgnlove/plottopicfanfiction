// PTF 82: account-role-specific guide content and local onboarding state.
export const TOUR_RELEASE82='84';
const roles=['owner','author','reader','guest'];
export const role82=r=>roles.includes(r)?r:'guest';
export const roleLabel82=r=>({owner:'Chủ web',author:'Tác giả',reader:'Người dùng',guest:'Khách'}[role82(r)]);
export const canWrite82=r=>r==='owner'||r==='author';
export const newKey82=uid=>'ptf.tour.new82.'+encodeURIComponent(uid);
export const seenKey82=(uid,role)=>'ptf.tour.release'+TOUR_RELEASE82+'.'+encodeURIComponent(uid)+'.'+role82(role);
export function tourDecision82({uid,role,ready,pending=false,seen=false,blocked=false}){
 if(!ready||!uid||role82(role)==='guest')return 'none';
 if(blocked)return pending||!seen?'wait':'none';
 return pending?'full':seen?'none':'update';
}
const login=['Đăng nhập Google trên Android','APK tự nhận kết quả nếu Chrome không tự quay lại. Có nút Mở lại PTF trên trang xác minh.'];
const video=['Ăn đêm · APK 2.18','Tập công khai có trình phát Android riêng, tải theo đoạn có thử lại và lưu vị trí khi quay về.'];
const chapters=['Mở khóa chương','Mua combo hoặc chọn nhiều chương ngay cạnh danh sách. Chương đã mua có biểu tượng ổ khóa mở.'];
const author=['Không gian viết','Khóa từ mục thứ 50 theo thứ tự thực tế, bao gồm văn án và ngoại truyện. Tác giả vẫn có thể đặt miễn phí.'];
const owner=['Quản trị và quyền đọc','Quy tắc khóa chương được dùng chung trên máy chủ và giao diện.'];
export function releaseNotes82(raw){const r=role82(raw),rows=[login,video,chapters];if(r==='author'||r==='owner')rows.push(author);if(r==='owner')rows.push(owner);return rows;}
export function updateSteps82(raw){const r=role82(raw),rows=[['community','[aria-controls=ptf-forum-menu]',...login],['night','.night-tile button[aria-label^="Xem "],.night-page input[aria-label^="Tìm video"]',...video],['explore','.work-card,.ptf-nav [data-page=explore]',...chapters]];if(r==='author'||r==='owner')rows.push(['workspace','.ptf-writing',...author]);rows.push(['finish','[aria-controls=ptf-forum-menu]','Hoàn tất tham quan điểm mới','Bạn có thể xem lại trong Cài đặt app.']);return rows;}
export function fullSteps82(raw,original){
 const r=role82(raw),logged=r!=='guest',write=canWrite82(r);
 return original.filter(([page,selector,title])=>{
  if(['profile','settings','missions','chat','bell'].includes(page)&&!logged)return false;
  if(page==='workspace'&&!write&&!(r==='reader'&&title==='Đăng ký quyền tác giả'))return false;
  if(page==='night'&&title.includes('Studio')&&!write)return false;
  if(page==='admin'&&r!=='owner')return false;
  return true;
 });
}
