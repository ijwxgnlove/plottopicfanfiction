// PTF 82: account-role-specific guide content and local onboarding state.
export const TOUR_RELEASE82='83';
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
const intro=['Màn hình khởi động mới','Logo mèo bật lên, tên PTF xuất hiện từng chữ, mèo chạy trên thanh tiến trình. Màu sắc tự theo giao diện đã chọn.'];
const update=['Cập nhật đúng phiên bản','Chỉ nhắc tải lại khi website thực sự có bản mới. APK được kiểm tra riêng; phiên bản 2.17 vẫn tải từ PTF.'];
const comment=['Bình luận trên điện thoại','Các nút trích dẫn, đính kèm, ghi âm, bình chọn và sự kiện hiện trực tiếp. @, # và mặt cười được ẩn trên điện thoại.'];
const video=['Ăn đêm · APK 2.17','Ẩn số tập trên tiêu đề; giữ nút chuyển tập. APK dùng bộ tải từng đoạn video công khai, thử lại và chuyển đường phát khi cần.'];
const readerSync=['Đồng bộ thiết bị','Xác nhận kho riêng một lần trên mỗi thiết bị. Khi mạng gián đoạn PTF tự thử lại, giữ dữ liệu còn khác nhau để kiểm tra.'];
const authorSync=['Đồng bộ tác phẩm và bản nháp','Ghi nhớ xác nhận kết nối kho riêng, thử lại khi có mạng và không tự ghi đè bản nháp thật sự khác nhau.'];
const ownerSync=['Đồng bộ nội dung công khai và kho riêng','Ghi nhớ xác nhận kết nối kho riêng; sau khi nhận dữ liệu PTF kiểm tra lại phiên bản công khai và chỉ yêu cầu xử lý nếu còn khác nhau.'];
export function releaseNotes82(raw){
 const r=role82(raw),list=[intro,update,video,comment];
 if(r!=='guest')list.push(r==='owner'?ownerSync:r==='author'?authorSync:readerSync);
 return list;
}
export function updateSteps82(raw){
 const r=role82(raw);
 const list=[['community','[aria-controls=ptf-forum-menu]',...intro],['community','[aria-controls=ptf-forum-menu]',...update],['night','.night-tile button[aria-label^="Xem "],.night-page input[aria-label^="Tìm video"]',...video],['community','.comment-actions79,.ptf-nav [data-page=community]',...comment]];
 if(r!=='guest')list.push(['settings','[data-tour-sync82]',...(r==='owner'?ownerSync:r==='author'?authorSync:readerSync)]);
 list.push(['finish','[aria-controls=ptf-forum-menu]','Hoàn tất tham quan điểm mới','Bạn đã xem các điểm mới phù hợp với tài khoản. Mở menu PTF → Cài đặt app để xem lại.']);
 return list;
}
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
