// PTF 82: account-role-specific guide content and local onboarding state.
export const TOUR_RELEASE82='92';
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
const video=['Ăn đêm · APK 2.22','Tối ưu tải đoạn đầu, tải trước các byte video công khai, nối lại khi tua và duy trì phát nền.'];
const help=['Mở khóa chương','Kiểm tra đúng số dư và quyền sở hữu, xác nhận giá trước mua chương, mua hàng loạt hoặc trọn bộ, nhận xác nhận sau mua và giữ ngày đăng chương.'];
const helpOwner=['Kiểm tra giao dịch','Phân biệt quyền đọc miễn phí tạm thời với sở hữu chương lâu dài; xác nhận mua chống trừ điểm lặp.'];
const entry=["Màn hình chào PTF","Mèo chạy tải giao diện, cảnh báo khi vào lần đầu hoặc sau cập nhật, thông báo APK mới."];
const chapters=['Mở khóa chương','Mua chương từ 300 Poppy Cat/chương, mua trọn bộ truyện đã hoàn thành và nhận ưu đãi ngày đặc biệt.'];
const author=['Không gian viết','Khóa từ mục thứ 50 theo thứ tự thực tế, bao gồm văn án và ngoại truyện. Tác giả vẫn có thể đặt miễn phí.'];
const owner=['Quản trị và quyền đọc','Tab Ngày đặc biệt cạnh Mã Poppy Cat: tạo ưu đãi giảm giá, tặng mèo bông và mở khóa đọc theo thời hạn.'];
export function releaseNotes82(raw){const r=role82(raw),rows=[['Thông báo Chrome','Đăng ký nhận thông báo nền cho chương, bài đăng, phản hồi và lượt theo dõi.'],['Quy chế hoạt động','Mục riêng nằm ngay dưới Điều khoản.'],help,login,['Màn hình chào','Mèo chạy trong 4 giây; hướng dẫn lần đầu và điểm mới tách riêng.']];if(r==='author'||r==='owner')rows.push(['Khôi phục tác phẩm','Tải lại các tác phẩm đã xuất bản của đúng tài khoản, giữ nguyên bản nháp.']);if(r==='owner')rows.push(helpOwner);return rows;}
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
