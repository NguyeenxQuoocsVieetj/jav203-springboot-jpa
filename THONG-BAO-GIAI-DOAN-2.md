# Thông báo: chức năng phụ thuộc Giai đoạn 2

Các chức năng dưới đây thuộc Giai đoạn 1 nhưng phụ thuộc vào module hoặc thông tin của Giai đoạn 2, nên chưa hoàn thiện.

| Chức năng | Thông báo | Trạng thái |
|---|---|---|
| Dữ liệu gói tư vấn, chuyên viên, lịch đặt | Chức năng này đang dùng dữ liệu mẫu trong bộ nhớ. Sẽ hoàn thiện khi kết nối cơ sở dữ liệu ở Giai đoạn 2 (Entity và Repository). | Đã xong một phần (M3): gói tư vấn, loại gói và chuyên viên đã đọc từ cơ sở dữ liệu qua Repository. Lịch đặt vẫn lưu trong bộ nhớ, sẽ chuyển sang cơ sở dữ liệu ở M7. |
| Danh sách lịch đặt | Trang này hiển thị toàn bộ lịch đặt. Chức năng này phụ thuộc vào phân quyền theo vai trò ở Giai đoạn 2, nên hiện chưa hoàn thiện. | Chưa làm |
| Cập nhật trạng thái lịch đặt | Chức năng này phụ thuộc vào quản lý lịch đặt của Admin ở Giai đoạn 2, nên hiện chưa hoàn thiện. | Chưa làm |
| Đặt lịch chưa gắn với tài khoản | Chức năng này phụ thuộc vào đăng nhập và quản lý tài khoản ở Giai đoạn 2, nên hiện chưa hoàn thiện. | Chưa làm |
| Phân trang và sắp xếp danh sách | Chức năng này phụ thuộc vào truy vấn phân trang ở Giai đoạn 2, nên hiện chưa hoàn thiện. | Đã xong (M3): 6 gói mỗi trang, có Đầu, Trước, Sau, Cuối, tổng số trang và tổng số gói. Sắp xếp theo giá, tên, mới nhất và phổ biến. Giữ điều kiện tìm kiếm khi chuyển trang. |
