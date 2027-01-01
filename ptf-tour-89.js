// PTF 82: account-role-specific guide content and local onboarding state.
export const TOUR_RELEASE82='89';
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
const login=['Đăng nhập Google & Facebook','Xác minh trong trình duyệt, lưu phiên dài hơn và đồng bộ với đúng tài khoản.'];
const video=['Ăn đêm · APK 2.20','Trình phát Android hỗ trợ nghe nền khi tắt màn hình, có điều khiển trong thông báo.'];
const help=['Điều khoản & Hỗ trợ','Menu có điều khoản, bảo mật, chính sách tiêu dùng và FAQ. Gửi hỗ trợ qua email hoặc Facebook, mục tiêu phản hồi trong 24 giờ.'];
const helpOwner=['Hộp hỗ trợ','Quản trị Web có tab Hỗ trợ để xem yêu cầu, hạn 24 giờ và cập nhật trạng thái.'];
const entry=["Màn hình chào PTF","Mèo chạy tải giao diện, cảnh báo khi vào lần đầu hoặc sau cập nhật, thông báo APK mới."];
const chapters=['Mở khóa chương','Mua lẻ từ 300 Poppy Cat/chương, mua trọn bộ truyện đã hoàn thành và nhận ưu đãi ngày đặc biệt.'];
const author=['Không gian viết','Khóa từ mục thứ 50 theo thứ tự thực tế, bao gồm văn án và ngoại truyện. Tác giả vẫn có thể đặt miễn phí.'];
const owner=['Quản trị và quyền đọc','Tab Ngày đặc biệt cạnh Mã Poppy Cat: tạo ưu đãi giảm giá, tặng mèo bông và mở khóa đọc theo thời hạn.'];
export function releaseNotes82(raw){const r=role82(raw),rows=[help];if(r==='author'||r==='owner')rows.push(author);if(r==='owner')rows.push(helpOwner);return rows;}
export function updateSteps82(raw){const r=role82(raw),rows=[['community','[aria-controls=ptf-forum-menu]',...help]];if(r==='author'||r==='owner')rows.push(['workspace','.ptf-writing',...author]);rows.push(['finish','[aria-controls=ptf-forum-menu]','Hoàn tất tham quan điểm mới','Bạn có thể xem lại trong Cài đặt app.']);return rows;}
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
