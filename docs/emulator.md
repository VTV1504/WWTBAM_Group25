# Chạy Millionaire Quiz trên Android Emulator

Hai cấu hình dưới đây dùng Pixel 10 Pro làm mẫu. Chọn theo tài nguyên của máy tính chạy Android Studio. Kích thước màn hình ghi theo chiều dọc của thiết bị. Game tự xoay ngang khi mở.

| Thiết lập | Máy 4 nhân, 8 luồng, khoảng 20 GB RAM | Máy 8 nhân, 16 luồng, 32 GB RAM |
| --- | --- | --- |
| CPU giả lập | 4 lõi | Thử 6 lõi nếu AVD hỗ trợ |
| RAM giả lập | 4096 MB | Bắt đầu ở 6144 MB, có thể thử 8192 MB nếu máy còn nhiều RAM |
| Độ phân giải | 720 × 1600 | 1280 × 2856 |
| Mật độ | 270 dpi | 480 dpi |
| Đồ họa | Hardware / Host | Hardware / Host |
| Mức kiểm chứng | Đã thử nhạc câu 6 trên Core i5-1135G7 | Đề xuất để thử, chưa đo trên máy 8 nhân |

Có thể phóng to cửa sổ giả lập ở cả hai cấu hình. Nếu muốn chơi toàn màn hình trên máy đang tải cao, thử phóng to cửa sổ ở 720 × 1600 trước. Gemma trong bản này dùng một luồng suy luận trên x86_64. Việc tăng số lõi cho máy ảo có thể giúp Android xử lý các tác vụ khác, nhưng không tự tăng số luồng của Gemma.

## 1. Tạo hoặc chỉnh máy ảo

1. Trong Android Studio, mở **Tools → Device Manager**. Chọn **Create Virtual Device** và chọn Pixel 10 Pro nếu có. Với máy ảo hiện có, dừng máy rồi chọn **Edit**. Có thể dùng **Duplicate** để thử cấu hình riêng.
2. Trên máy Windows Intel hoặc AMD, chọn ảnh hệ thống Android x86_64, chẳng hạn API 36. Mở phần cài đặt nâng cao và đặt **Multi-Core CPU**, **RAM** và **Graphics** theo bảng. Nếu không chỉnh được một mục, giữ giá trị mà cấu hình thiết bị hỗ trợ. Chừa khoảng 4 GB trống trong bộ nhớ trong của Android nếu muốn tải Gemma.
3. Lưu cấu hình và khởi động máy ảo. Đợi Android vào màn hình chính rồi chọn máy ảo trong danh sách thiết bị của dự án và bấm **Run**. Để thử Gemma, làm theo [hướng dẫn cài mô hình](../README.md#chơi-trên-điện-thoại).

Tên các mục có thể khác theo phiên bản Android Studio. Xem [quản lý AVD](https://developer.android.com/studio/run/managing-avds) và [tăng tốc phần cứng](https://developer.android.com/studio/run/emulator-acceleration) của Android Developers.

## 2. Thay đổi độ phân giải và mật độ

Trên Windows, mở PowerShell khi máy ảo đang chạy. Nếu SDK nằm ở vị trí khác, sửa đường dẫn tương ứng. Lệnh đầu tiên liệt kê thiết bị để bạn chọn đúng máy ảo.

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
```

Thay `emulator-5554` bằng mã máy ảo vừa liệt kê. Kiểm tra kích thước và mật độ trước khi đổi. Nếu đã có giá trị **Override**, ghi lại để có thể khôi phục sau.

```powershell
$device = "emulator-5554"
& $adb -s $device shell wm size
& $adb -s $device shell wm density
& $adb -s $device shell wm size 720x1600
& $adb -s $device shell wm density 270
```

Các giá trị này áp dụng cho toàn bộ máy ảo và có thể được giữ qua lần khởi động sau. Để trở về kích thước và mật độ mặc định của thiết bị, chạy cả hai lệnh sau.

```powershell
& $adb -s $device shell wm size reset
& $adb -s $device shell wm density reset
```

## 3. Nếu nhạc bị rè hoặc cuộc gọi chậm

- Đợi Gradle và Android khởi động xong rồi thử **Play Offline**. So sánh cùng một đoạn nhạc khi tắt và bật Gemma. Nếu máy đang thiếu RAM, thử giảm độ phân giải trước khi cấp thêm lõi hoặc RAM cho giả lập.
- Nếu âm thanh tai nghe Bluetooth giảm chất lượng ngay khi mở máy ảo, xem [hướng dẫn tắt đầu vào micro của giả lập](https://developer.android.com/studio/run/emulator-troubleshooting). Trò chơi không cần micro cho Phone-A-Friend.
- Sau tiếng ping, Phone-A-Friend quay số 11 giây và Three Wise Men quay số 10 giây. Bấm **End call** để thoát sớm nếu cần. Quyền trợ giúp vẫn được tính là đã dùng.
- Xem [bài kiểm tra trên thiết bị](performance.md) để đo thời gian phát và số lần cạn bộ đệm. Nếu có điện thoại thật, thử cùng APK trên điện thoại để đối chiếu.
