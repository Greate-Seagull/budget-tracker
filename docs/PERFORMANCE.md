# Hiệu năng trên thiết bị

Thay đổi ngày 17/12/2026 dành cho realme C71 (RMX5303, Android 16).

- Thanh chọn tab: 1.000 ms → 240 ms. Các tab chính đổi nội dung trực tiếp;
  màn con vẫn dùng chuyển động 240–260 ms. Bấm lại tab đang chọn không điều hướng lại.
- Bộ lọc dùng danh sách dựng theo vùng hiển thị. Phần ngày và khoảng tiền mở
  khi bấm tiêu đề; phần tóm tắt luôn hiển thị giá trị hiện tại. Các ô ngày chỉ
  hiển thị và mở lịch, không khởi tạo bộ nhập văn bản/focus không cần thiết.
- Tái sử dụng kiểu phần tử trong danh sách và bộ định dạng số theo từng luồng.
- Chia sẻ một luồng giao dịch đã chuyển đổi giữa danh sách và histogram;
  chuyển việc đổi dữ liệu sang luồng nền. Truy vấn thống kê loại bỏ kết quả
  không đổi; biểu đồ tái sử dụng dataset khi dữ liệu không đổi.

Không thay đổi schema database hoặc định dạng tệp sao lưu trong đợt tối ưu này.

## Build

`gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest`

`gradlew.bat :app:assembleOptimized`

Variant `optimized` tắt debug và bật R8 cho toàn bộ ứng dụng. Variant này dùng
khóa debug trên máy và cùng application ID để cập nhật bản đang cài, giữ dữ liệu.
Đây là variant dùng nội bộ; bản phát hành lên cửa hàng cần khóa phát hành riêng.
Trong Android Studio chọn Build Variants → optimized rồi Run để dùng bản này;
chọn debug khi cần gỡ lỗi bằng debugger.

## Kiểm chứng

Đo bằng `adb shell dumpsys gfxinfo com.lichsu.budget_tracker reset` và
`adb shell dumpsys gfxinfo com.lichsu.budget_tracker framestats`.
Giữ nguyên dữ liệu, độ phân giải và thiết lập màn hình. Các lượt cuộn gồm
bốn lần lên/xuống; bộ lọc được mở/đóng bốn lần. Không thêm, sửa hoặc xóa dữ liệu
tài chính khi đo. Kiểm thử ghi dữ liệu dùng database riêng.

Tỷ lệ khung hình trễ chỉ mô tả lượt đo, không phải FPS cố định. Độ dài animation
và số khung hình thay đổi sau tối ưu nên cần xem cả số frame trễ/thao tác.
Kết quả debug và optimized phải được ghi riêng; không quy toàn bộ chênh lệch
giữa hai variant cho thay đổi mã nguồn. JIT, tải nền và tần số quét thích ứng
cũng ảnh hưởng kết quả. Chưa thay thế benchmark dài hạn với database rất lớn.

Tham khảo: [Compose performance](https://developer.android.com/develop/ui/compose/performance),
[dumpsys gfxinfo](https://developer.android.com/tools/dumpsys).

## Kết quả bản bàn giao

54 unit test đạt. 23 instrumentation test trên realme đạt với bản debug cuối,
gồm bộ lọc 30 danh mục, mở phần ngày/khoảng tiền, giữ lựa chọn sau cuộn,
Áp dụng/Đặt lại, migration database và các chức năng TV1/TV3.
Bản optimized đã cài cập nhật và đi qua các màn trên điện thoại.

So sánh bản debug trước đợt tối ưu với bản optimized bàn giao, cùng realme và
dữ liệu hiện có. Đây là cải thiện tổng hợp của thay đổi mã và R8/tắt debug,
không phải so sánh hai bản cùng cấu hình build:

| Thao tác | Debug trước | Optimized bàn giao | Frame trễ / tổng frame ở bản bàn giao |
|---|---:|---:|---:|
| Mở/đóng bộ lọc 4 lần | 6,28% | 2,99% | 23 / 768 |
| Cuộn Giao dịch | 0,97% | 0,97% | 4 / 411 |
| Cuộn Thống kê có biểu đồ | 2,66% | 1,01–1,66% | 7 / 695; 12 / 721 |
| Cuộn Hạn mức | 4,56% | 1,36–1,56% | 10 / 733; 11 / 704 |
| Cuộn Cài đặt | 2,12% | 0,85–1,39% | 6 / 705; 10 / 721 |
| Cuộn Danh mục | 1,82% | 0,69% | 5 / 722 |
| Cuộn Giao dịch lặp | 2,97% | 0,96% | 7 / 730 |

APK trước: 21.895.611 byte; optimized: 2.879.871 byte, giảm khoảng 87%.
Thiết bị không báo thermal throttling (Thermal Status 0) khi kết thúc.
Khoảng giá trị thể hiện hai lượt đo; lượt xác nhận lại kiểm tra tiêu đề màn
trước khi cuộn. Màn nhập giao dịch đã mở/đóng không lưu trên bản optimized;
không ghi nhận lỗi AndroidRuntime trong các lượt kiểm tra cuối.
