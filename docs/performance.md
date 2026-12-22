# Bộ nhớ sân khấu và nhạc cuối ván

## Kiểm tra intro và nhạc menu từ bản 1.7.3

Mở game, xem intro rồi bấm **Quit** ở menu. Mở lại từ Home hai lần. Xem hình trong mỗi lần mở vì sự kiện `first frame` chỉ xác nhận bộ giải mã đã gửi khung hình tới bề mặt video. Khi máy ảo bị lỗi hiển thị, ngay cả Home cũng có thể mất icon.

Ở lần cuối, để game ở menu ít nhất bốn phút, giữ màn hình sáng và không đưa game xuống nền. Dùng PowerShell để đọc nhật ký của tiến trình đang chạy.

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$gamePid = & $adb shell pidof -s vn.group25.dinhtrithuc
if (-not $gamePid) { throw "Open the game first" }
& $adb logcat -d "--pid=$gamePid" -s QuizVideo:D QuizAudio:D |
    Select-String 'first frame|Intro.mp4 underruns|Explain The Game.mp3 playing=false position=0ms'
```

Mỗi lần phát hết nhạc menu, `played` tăng khoảng 34.460 ms. Trừ hai giá trị liên tiếp trong cùng một lượt ở menu để tính độ dài một vòng. Nếu các vòng chỉ còn khoảng 20 giây dù `speed=1.0`, thử [Cold Boot](emulator.md#cold-boot) rồi đo lại. Nếu `underruns` tăng trong intro, có lúc bộ đệm âm thanh bị cạn. Đây là phép đo khác với tốc độ phát.

### Kết quả trên Pixel 10 Pro Quiz

Bản 1.7.3 được thử sau Cold Boot trên API 37 x86_64, 4 lõi, RAM 4096 MB, đồ họa Host, độ phân giải 1280 × 2856. Cả ba lần mở game đều có hình intro, kể cả hai lần mở lại sau **Quit**. Khi đưa game xuống nền và mở lại, video tiếp tục từ giây thứ ba. Hai lần mở đầu có 24 và 11 lần cạn bộ đệm intro, lần phát trọn vẹn tiếp theo có 0.

| Đoạn nhạc | Độ dài tệp | Thời gian trình phát hoạt động |
| --- | ---: | ---: |
| Explain The Game, 6 vòng | 34,46 giây/vòng | 34,62–34,91 giây/vòng |
| Final Answer câu 6 | 18,13 giây | 18,49 giây |
| Correct Answer câu 6 | 6,19 giây | 6,53 giây |

## Âm thanh và cuộc gọi từ bản 1.7.2

Để thử phát trọn đoạn chốt đáp án và báo đúng, sau đó chạy hai cuộc gọi ở câu 7, cài hai APK theo hướng dẫn bên dưới rồi chạy lệnh sau trên máy thử. Nếu đã cài và bật Gemma, bài kiểm tra sẽ dùng mô hình.

```powershell
adb shell am instrument -w vn.group25.dinhtrithuc.test/vn.group25.dinhtrithuc.CallCheck
adb logcat -d -s QuizAudio:D QuizCall:D QuizCheck:I
```

Để chỉ thử nhạc, thêm `-e audioOnly true` sau `-w`. Bài kiểm tra chờ kết thúc tự nhiên cho cả hai tệp ở câu 6. So sánh `played` (thời gian thực khi trình phát đang chạy) và `position` (vị trí trong tệp) với độ dài 18,13 giây và 6,19 giây. Số liệu `QuizCheck` bao gồm thời gian chuyển màn hình và khởi tạo bộ giải mã. Nhật ký của trình phát không đo được tín hiệu ra loa của máy tính. Để kiểm tra hiện tượng rè, nghe cùng một đoạn trên máy ảo sau khi khởi động xong và trên điện thoại thật, giữ nguyên âm lượng và trạng thái Gemma.

Khi người chơi đang gọi, đồng hồ dùng thời gian thực chỉ trong lúc ứng dụng hoạt động. Mỗi nửa giây app kiểm tra lại tiến độ để bắt kịp nếu bộ hẹn giờ bị gián đoạn. Cả **End call** và **Continue** nằm ngoài khung cuộn lời thoại.

## Phạm vi của bản 1.7.1

[StageImages](../app/src/main/kotlin/vn/group25/dinhtrithuc/StageImages.kt) dùng [ImageDecoder.setCrop](https://developer.android.com/reference/android/graphics/ImageDecoder#setCrop(android.graphics.Rect)) để giữ phần ảnh mà giao diện sử dụng. Mỗi ảnh được nạp khi cần lần đầu và dùng chung trong cùng một màn hình ứng dụng. Ảnh sàn được thu theo chiều dọc trước khi vẽ vì toàn cảnh cũng chỉ dùng 25,8% chiều cao màn hình cho sàn.

| Ảnh | Kích thước cũ | Kích thước giữ trong bộ nhớ |
| --- | ---: | ---: |
| Nền sao | 1920 × 1080 | 560 × 1080 |
| Bốn biểu tượng | 1920 × 1080 | 472 × 71 |
| Logo phía sau | 1290 × 720 | 468 × 468 |
| Họa tiết sàn | Chưa có | 1254 × 448 |

Với 4 byte mỗi điểm ảnh và một bản mỗi ảnh, dung lượng ước tính giảm từ 19,36 MiB xuống 5,41 MiB. Đây chỉ là bộ nhớ của các ảnh trong bảng. Bộ nhớ tạm khi giải mã, bản sao trên GPU, bảng đáp án, chữ, âm thanh và tiến trình Gemma được tính riêng. Trên thiết bị có thể đối chiếu bằng `adb shell dumpsys meminfo -s vn.group25.dinhtrithuc` và đo riêng `vn.group25.dinhtrithuc:gemma` khi đang chạy mô hình.

Đồng hồ trợ giúp giữ lại đường viền 577 điểm giữa các lần cập nhật. Góc máy chỉ khiến sân khấu vẽ lại khi giá trị thay đổi, theo [hướng dẫn tối ưu Compose](https://developer.android.com/develop/ui/compose/performance/bestpractices). Số luồng suy luận, mô hình, độ khó, tốc độ nhạc và thời gian hiệu ứng được giữ nguyên.

## Kiểm tra trên Android

Chạy trên máy thử nghiệm đang mở khóa. Bài kiểm tra khởi động lại tiến trình game. Đóng ván đang chơi trước khi chạy.

```powershell
.\gradlew installDebug installDebugAndroidTest
adb shell am instrument -w vn.group25.dinhtrithuc.test/vn.group25.dinhtrithuc.SoundCheck
adb logcat -d -s QuizAudio:D
```

[SoundCheck](../app/src/androidTest/kotlin/vn/group25/dinhtrithuc/SoundCheck.kt) bỏ qua phần đầu ván và rút ngắn các bước xác nhận để đi qua câu 11–15. Cảnh thắng, trả lời sai ở câu 12 và Walk Away ở câu 14 chuyển sang tổng kết bằng sự kiện kết thúc nhạc thật. Bài kiểm tra không khởi động Gemma. Dòng `Three endings reached` xác nhận cả ba trạng thái. Kiểm tra riêng log của tiến trình vừa chạy để xác nhận phát nhạc.

- Tại câu 5 và 10, bài kiểm tra chờ nhạc báo đúng tự kết thúc rồi kiểm tra tiến độ đổi màu ở giữa và cuối đoạn mở đầu Move To. Cả năm bản Move To có đoạn nhạc mạnh ở 2 giây đầu. Đèn lấy vị trí phát thực tế trong đoạn này để nội suy màu. Nếu bỏ qua, đèn chuyển tiếp từ màu hiện có.
- Từng bản Cue từ câu 11 đến 15 phải có `playing=true`.
- Sau Jackpot Winner, Wrong Answer hoặc Walk Away phải có một lượt Session End. Nếu để màn hình tổng kết mở, vị trí cuối khoảng 10.870 ms, tốc độ 1.0. Kiểm tra `underruns` và các dòng `Retry` nếu nghe tiếng đứt quãng.
- Khi app ra nền hoặc nhạc câu hỏi được tạm dừng cho trợ giúp, phần kiểm tra kẹt nhạc cũng tạm dừng. Khi phát lại, app thử khôi phục ở vị trí đang nghe nếu đầu phát báo lỗi hoặc không tiến trong bốn lần kiểm tra liên tiếp. Sau hai lần thử không thành công, app ghi lỗi và cho phép ván tiếp tục.

Nên đo thêm trên máy ARM64 với Gemma đang chạy trước khi thay đổi số luồng suy luận. Nếu đo pin hoặc thời gian khung hình, dùng cùng thiết bị, độ sáng, trạng thái mô hình và chuỗi thao tác cho cả hai phiên bản.
