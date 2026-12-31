// PTF 82: account-role-specific guide content and local onboarding state.
export const TOUR_RELEASE82='82';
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
const video=['Ăn đêm · Phát video','Video tự thử tải lại khi đường truyền bị gián đoạn. Có cảnh báo dưới tiêu đề, nút YouTube khi tác giả đã gắn liên kết.'];
const library=['Ăn đêm · Lưu video','Bỏ hàng cảm xúc và nút lưu trùng lặp. Mở dấu ba chấm để thêm Xem sau hoặc danh sách phát; sao đánh giá vẫn được giữ.'];
const mobile=['Giao diện điện thoại','Nút xem tác phẩm gọn một hàng; các tiện ích bình luận được thu gọn. Biểu tượng chia sẻ Facebook, X và Threads được căn giữa, dễ nhìn cả khi dùng chế độ tối.'];
const notice=['Thông báo','Tải lại khi kết nối trở lại, ghi nhớ trạng thái đã đọc và hiển thị các thông báo liên quan đến tài khoản của bạn.'];
const readerSync=['Đồng bộ thiết bị','Nếu đã bật kho riêng, trạng thái đọc, hồ sơ và dữ liệu phù hợp được đồng bộ lại khi mạng ổn định; các bản thực sự khác nhau vẫn được giữ để bạn kiểm tra.'];
const authorSync=['Đồng bộ tác phẩm và bản nháp','Giảm xung đột do khác dấu thời gian, tự thử lại khi mất mạng. Nếu hai thiết bị sửa nội dung khác nhau, PTF vẫn giữ hai bản để tác giả kiểm tra.'];
const ownerSync=['Đồng bộ nội dung công khai & kho riêng','PTF nhận diện những bản chỉ khác dấu thời gian mà không phải đăng lại. Trường hợp thực sự khác nội dung vẫn cần chủ tài khoản kiểm tra trước khi xuất bản.'];
const chapters=['Không gian viết · Giá chương','Ô giá mở chương nằm cùng hàng với tùy chọn mở miễn phí khi đủ chỗ.'];
const youtube=['Studio · Liên kết YouTube','Tác giả có thể gắn hoặc sửa link YouTube riêng cho mỗi tập video. Nút YouTube của khách chỉ hoạt động khi tập có liên kết hợp lệ.'];
export function releaseNotes82(raw){
 const r=role82(raw);
 const list=[video,library,mobile];
 if(r!=='guest')list.push(notice,r==='owner'?ownerSync:r==='author'?authorSync:readerSync);
 if(canWrite82(r))list.push(chapters,youtube);
 list.push(['Hai chế độ tham quan','Tài khoản mới được giới thiệu toàn diện; người đã sử dụng PTF có thể tham quan nhanh các điểm mới phù hợp với quyền tài khoản.']);
 return list;
}
const finish=['finish','[aria-controls=ptf-forum-menu]','Hoàn tất tham quan điểm mới','Bạn đã xem những thay đổi phù hợp với tài khoản. Vào menu logo PTF → Cài đặt app để xem lại hoặc chọn tham quan toàn diện.'];
export function updateSteps82(raw){
 const r=role82(raw);
 const result=[
 ['night','.night-tile button[aria-label^="Xem "],.night-page input[aria-label^="Tìm video"]',...video],
 ['night','.night-tile summary[aria-label="Thêm tùy chọn"],.night-page input[aria-label^="Tìm video"]',...library],
 ];
 if(canWrite82(r)){
  result.push(['workspace','.chapter-price-row81,.ptf-writing [data-save66],.ptf-nav [data-page=workspace]',...chapters]);
  result.push(['night','.night-side [aria-label=Studio],.studio-primary,.night-page [aria-label="Mở thanh bên"]',...youtube]);
 }
 if(r!=='guest'){
  result.push(['bell','.notification-box>button',...notice]);
  result.push(['settings','[data-tour-sync82]',...(r==='owner'?ownerSync:r==='author'?authorSync:readerSync)]);
  result.push(['profile','.ptf-allworks81,.ptf-account-page h1,[aria-label^="Chuyển tài khoản"],.ptf-nav [data-page=me]',...mobile]);
 }else result.push(['community','input[aria-label="Tìm bài đăng"]',...mobile]);
 result.push(finish);
 return result;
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
