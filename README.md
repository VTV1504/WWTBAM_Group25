# Millionaire Quiz 1.7.3

Nhánh `main` chứa bản hiện hành. Các bản lưu trên GitHub gồm [1.7.2](https://github.com/VTV1504/WWTBAM_Group25/tree/archive/v1.7.2), [1.7.1](https://github.com/VTV1504/WWTBAM_Group25/tree/archive/v1.7.1) và [1.4.0](https://github.com/VTV1504/WWTBAM_Group25/tree/archive/v1.4.0).

Bản 1.7.3 phát intro trên một bề mặt video riêng và chờ bề mặt sẵn sàng mới phát tiếng. Nếu Pixel 10 Pro bị vỡ icon, đen màn hình hoặc tua nhanh nhạc, hãy [khởi động nguội máy ảo](docs/emulator.md#cold-boot) trước khi thử lại.

Mặt sàn dùng [họa tiết từ logo](app/src/main/res/drawable-nodpi/stage_floor.png) đã bỏ chữ và hình thoi. Họa tiết chiếu theo hình elip của sàn và đổi màu đồng bộ với đèn. Nhạc **Session End** phát một lần khi hiện tổng kết sau khi thắng jackpot, trả lời sai hoặc chọn Walk Away. Về menu sẽ chuyển sang nhạc sảnh.

Game đố vui tiếng Anh dành cho màn hình ngang, viết bằng Kotlin và Jetpack Compose. Gemma chạy trên thiết bị. Chỉ chế độ Online mới gửi truy vấn tìm kiếm đến Wikipedia. Điểm thưởng là tiền giả lập.

## Lấy mã nguồn

Cài [Git LFS](https://git-lfs.com/) để tải nhạc, video intro và ảnh GIF. Chạy các lệnh sau trong PowerShell.

```powershell
git lfs install
git clone https://github.com/VTV1504/WWTBAM_Group25.git
cd WWTBAM_Group25
git lfs pull
```

Mở thư mục dự án bằng Android Studio và đồng bộ Gradle. Mô hình Gemma được tải riêng sau khi cài ứng dụng.

## Cấu hình Android Emulator cho bản 1.7.3

1. Trong Android Studio, mở **Tools → Device Manager**. Tạo máy **Pixel 10 Pro** hoặc dừng máy hiện có rồi chọn **Edit**.
2. Mở phần cài đặt nâng cao và áp dụng cấu hình đã thử trên Windows dưới đây.

| Thiết lập | Giá trị |
| --- | --- |
| System Image | Android 17, API 37, Google Play, x86_64 |
| CPU và RAM | 4 lõi, 4096 MB |
| Graphics | Hardware / Host |
| Độ phân giải và mật độ | 1280 × 2856, 480 dpi |
| Boot option | **Cold boot** |

3. Lưu cấu hình, chọn **Cold Boot Now** nếu máy đang dùng Quick Boot. Chờ Home hiện đủ icon rồi chọn máy ở Android Studio và nhấn **Run**. App tự xoay ngang.
4. Chọn **Play Offline** để thử ngay. Muốn chơi online, chừa khoảng 4 GB trống và cài Gemma theo hướng dẫn bên dưới.

Nếu icon Home bị vỡ, intro chỉ có tiếng hoặc nhạc bị tua nhanh, thử [Cold Boot từ PowerShell](docs/emulator.md#cold-boot) trước khi thay đổi CPU hoặc RAM. Không cần **Wipe Data**. Nếu máy tính tải cao, thử [720 × 1600 ở 270 dpi](docs/emulator.md). Xem [kết quả kiểm thử 1.7.3](docs/performance.md).

## Chơi trên điện thoại

1. Chạy ứng dụng từ Android Studio hoặc dùng `./gradlew assembleDebug` để tạo `app/build/outputs/apk/debug/app-debug.apk` rồi cài trên thiết bị Android 9 trở lên. Bản này dành cho thử nghiệm.
2. Xem intro hoặc bấm **Skip intro**. Chọn **Play Offline** hoặc **Play Online**. Đánh dấu **Tutorial** ở góc dưới bên phải để xem luật trước mỗi ván, sau đó nhấn **Play**. App nhớ lựa chọn này. **Quit** đóng trò chơi và xóa các phiên game khỏi danh sách ứng dụng gần đây. Khi game đang mở, nhấn lại biểu tượng sẽ đưa bạn về phiên hiện tại. Có thể chơi ngay với 600 câu tiếng Anh trong [bộ đề](app/src/main/assets/questions.txt).
3. Để tránh tranh tài nguyên với video, app bắt đầu nạp mô hình sau Intro. Khi thấy **Gemma 4 · Starting…**, đợi đến khi hiện **Gemma 4 · On** để chơi với AI. Nếu chưa cài, mở **Gemma 4** ở góc trái sảnh. Chọn một trong hai cách sau.
   - Tải [gemma-4-E2B-it.litertlm](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/ee5aff3ceb300961612fa38b314dd4ff8dfabea0/gemma-4-E2B-it.litertlm) vào thư mục Tải xuống của điện thoại, nhấn **Import file** và chọn tệp vừa tải.
   - Nhấn **Download** để app tải thẳng từ Hugging Face. Dùng Wi-Fi, chừa khoảng 4 GB trống và giữ app mở trong lúc cài. Nếu nhập từ bộ nhớ điện thoại, cần khoảng trống này ngoài tệp gốc.
4. Khi báo **Gemma is ready**, đóng bảng cài đặt. Nhấn **Play Online** để Gemma soạn đủ 15 câu bằng dữ kiện trên Wikipedia tiếng Anh. Thời gian ước tính 1–2 phút, có thể lâu hơn tùy CPU và mạng. Mỗi chặng gồm 5 câu. Ứng dụng hiển thị số câu đã qua kiểm tra và chỉ vào ván khi đủ đề và nhạc chào đã phát xong. Nếu thiếu câu, nhấn **Retry** để giữ những câu đã đạt và thử lại phần còn thiếu. **Main menu** hủy việc chuẩn bị. Nếu chưa bật mô hình, nút này mở bảng cài đặt Gemma. **Play Offline** vẫn dùng Gemma khi đã bật nhưng không tra cứu mạng. Tắt Gemma trong cùng bảng nếu thiếu bộ nhớ. Có thể xóa dữ liệu ứng dụng trong cài đặt Android để gỡ mô hình.

Gemma chạy bằng CPU qua [LiteRT-LM](https://developers.google.com/edge/litert-lm/android) 0.20.1 trên ARM64 hoặc x86_64. Máy cần đủ RAM để nạp mô hình và xử lý hội thoại. Sau khi cài, app có thể chơi ngoại tuyến. Không cần khóa API, máy chủ hay quyền đọc toàn bộ bộ nhớ.

Từ bản 1.2.1, [GemmaService](app/src/main/kotlin/vn/group25/dinhtrithuc/GemmaService.kt) chạy trong tiến trình riêng `:gemma`. Mô hình dùng một luồng CPU trên x86_64 và hai luồng trên ARM64. Ở chế độ offline, trò chơi soạn trước đến câu tiếp theo. Nếu dịch vụ mất kết nối hoặc suy luận quá 90 giây trong lúc chuẩn bị đề online, app báo lỗi và cho phép về menu. Nếu đã vào ván, người chơi tiếp tục với đề hiện có và trợ giúp dự phòng. Để thử lại, mở **Gemma 4** tại menu chính và bật lại mô hình. Tệp đã cài vẫn còn trên thiết bị.

## Diễn biến một ván

- Có 15 câu. Đúng câu 5 đảm bảo $500, đúng câu 10 đảm bảo $10,000. Nếu trả lời sai ở câu 5 hoặc 10 thì mốc đó chưa được tính. Câu 15 trị giá **$1 MILLION**.
- Trước mỗi câu 6–15, phần **Gain** hiển thị chênh lệch giữa giải thưởng tiếp theo và số tiền đang có. **Lose** là phần sẽ mất nếu trả lời sai và rơi về mốc an toàn. [Câu 6](app/build/screens/stakes6.png) và [câu 11](app/build/screens/stakes11.png) không có rủi ro mất tiền. Ở [câu 15](app/build/screens/stakes15.png), người chơi có thể tăng thêm $750,000 hoặc mất $240,000.
- Khi khóa đáp án, thanh mức thưởng trượt sang phải. Khi trả lời đúng câu 1–14, toàn bộ đèn chuyển xanh lá trước khi hai dãy đèn trần nháy từ ngoài vào giữa. Thanh đáp án đúng nháy xanh lá và vàng. Ba hàng lùi ra xa và [thanh tiền thưởng](app/build/screens/prize.png) tiến từ xa tới gần. Câu 1–4 rút gọn toàn bộ hiệu ứng theo đoạn nhạc 2,04 giây. Câu 5–14 giữ thời gian tiến vào 0,95 giây và hiện thưởng 2 giây. Ở câu 1–4, đèn trở lại màu xanh dương trong 0,72 giây khi thanh thưởng lùi ra xa. Từ câu 5 đến 14, đèn và mặt sàn giữ màu xanh lá cho đến khi nhạc **Move To** thực sự phát. Màu chuyển dần theo 2 giây đầu của bản nhạc. Nếu bấm **Start question** sớm, đèn chuyển tiếp từ màu hiện tại trong 0,72 giây. Ván chơi tự chuyển câu khi nhạc báo đúng kết thúc. Sau câu 5, phần giới thiệu mức thưởng xuất hiện tại chỗ trên cùng sân khấu. Khi thắng câu 15, đèn vàng bật ngay và thanh [MILLIONAIRE](app/build/screens/millionaire.png) giữ nguyên trên màn hình đến hết cảnh chiến thắng, [cây tiền trượt sang phải](app/build/screens/tree-exit.png) và góc nhìn mở rộng tới [toàn cảnh](app/build/screens/wide.png). Các đèn treo vàng sáng luân phiên theo chu kỳ 1,3 giây. Khi nhạc chiến thắng kết thúc, game tự mở tổng kết. Khi thắng, dừng chơi hoặc trả lời sai, màn hình kết thúc hiển thị thanh **TOTAL WINNINGS** ngay trên thanh tiền thực nhận.
- Chọn đáp án, sau đó **Lock in** hoặc **Change answer**. Khi chốt, các quyền trợ giúp và nút dừng bị khóa. Có thể bỏ qua đoạn nhạc chờ. Không giới hạn thời gian suy nghĩ.
- **Walk away** dùng được từ câu 1. Sau khi xác nhận, nhạc Walk Away phát và đáp án đúng nhấp nháy xanh lá. Người chơi nhận tiền ở câu đã vượt qua gần nhất hoặc $0 nếu dừng ngay câu đầu. Khi trả lời sai, đáp án đúng cũng nhấp nháy trước khi tổng kết theo mốc Safety Net. Bấm quay lại khi đang trả lời cũng mở hộp thoại này. Về sảnh để tạo ván khác.
- Mỗi trợ giúp dùng một lần. 50:50 loại ngẫu nhiên hai đáp án sai. Gọi bạn trả về một lựa chọn, khán giả có tổng cộng 100 phiếu, ba nhà thông thái cho ba ý kiến. Các phương án bị loại không được chọn lại.
- ViewModel giữ tiến độ khi Activity được tạo lại. Nếu hệ điều hành kết thúc tiến trình, lần mở sau sẽ bắt đầu từ intro.

## Trợ giúp theo nhạc

Trên màn hình ngang có camera bên phải, cây tiền và bốn nút trợ giúp được căn giữa theo toàn bộ chiều rộng của panel, tính cả phần nền kéo tới mép màn hình.

Khi chọn trợ giúp, biểu tượng sáng lên và app phát tiếng Ping riêng. Hộp thoại và nhạc chính bắt đầu sau Ping. Nếu trình phát bị kẹt, app tự mở hộp thoại sau tối đa 3 giây. Các mốc dưới đây tính từ đầu bản nhạc chính. Đồng hồ trò chơi chạy độc lập với trình phát âm thanh và Gemma, tạm dừng khi ứng dụng bị ẩn. Nút **End call** hoặc Back của Android cho phép kết thúc cuộc gọi từ lúc quay số. Nút **Continue** nằm ngoài phần cuộn khi đã có kết quả. Quyền trợ giúp đó vẫn được tính là đã dùng.

- **Phone-A-Friend** hiện Dialing... trong 11 giây, sau đó có 30 giây hội thoại.
- **Three Wise Men** hiện Dialing... trong 10 giây, tiếp theo là 30 giây thảo luận. Mỗi chuyên gia có một lượt.
- Khi gọi điện hoặc hỏi chuyên gia, vòng xanh trên đồng hồ chạy đủ 30 giây, sau đó chờ thêm 1 giây để công bố đáp án. Trong ván online, Gemma nhận trích đoạn của câu hỏi, những lựa chọn còn lại và phần trao đổi trước để lập luận.
- Mỗi cuộc gọi chia thành ba lượt 10 giây. Gemma bắt đầu soạn lời thoại ngay từ tiếng Ping. Câu hoàn thành trễ có thể dùng cho lượt tiếp theo. Mỗi lượt hiển thị từ đầu tiên ngay khi đến mốc và tiếp tục ở tốc độ 25 ký tự mỗi giây. Nếu câu chưa sẵn sàng hoặc không hợp lệ, game dùng lời thoại có sẵn cho lượt đó. Một giây sau khi hết giờ, app xác nhận đáp án đúng và giữ hộp thoại cho tới khi người chơi đóng.
- **Ask The Audience** hiện Feeding the question... trong 16 giây rồi chuyển sang **Poll The Audience**. Tại giây 32, bảng bốn cột bạc hiển thị tỉ lệ phiếu cho A–D.

## Hình ảnh và kiểu chữ

- [Màn hình chính](app/build/screens/home.png) và [bảng câu hỏi](app/build/screens/board.png) sử dụng logo từ giây 12,5 của [Intro.mp4](SFX/Intro.mp4). [StudioStage.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/StudioStage.kt) căn tâm logo cùng hai dải LED trong vùng chơi. Hai ghế có màn hình riêng trên trụ LED. Đèn hắt theo màu chủ đạo của từng chặng. Từ câu 11, màu ultramarine đậm hơn và ánh sáng xung quanh giảm. Khi [trả lời sai](app/build/screens/wrong.png), đèn chuyển đỏ. Intro phủ kín màn hình theo tỉ lệ gốc, có thể cắt bớt cạnh. Biểu tượng tròn lấy từ chính intro. Xem [câu 6](app/build/screens/level6.png), [câu 15](app/build/screens/level15.png) và [kết quả](app/build/screens/correct.png).
- [Straps.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Straps.kt) dùng các hàng từ olga_straps.png cho khung câu hỏi và đáp án, hiển thị bốn biểu tượng từ ảnh tree_reference.png ở đầu cây tiền. Các mức USD và mốc an toàn được vẽ theo dữ liệu ván chơi. Nền sao lấy từ vùng ngoài logo trong studio_sky.png, dùng ở menu, cây tiền và giữa hai dải LED. GIF cũ vẫn còn trong dự án.
- Dòng chữ MILLIONAIRE và các mức thưởng trong mọi trạng thái dùng [Copperplate CC Bold](https://github.com/CowboyCollective/CopperplateCC). Giấy phép được lưu trong [assets/licenses](app/src/main/assets/licenses).
- Bộ câu hỏi, đáp án và nhiều nhãn cố định có ảnh chữ Verdana được kết xuất theo cả cụm, kèm văn bản cho trình đọc màn hình. Dự án không đóng gói tệp font Windows. Tham khảo [hướng dẫn của Microsoft](https://learn.microsoft.com/en-us/typography/fonts/font-faq). Khi sửa bộ đề hoặc [danh sách nhãn](tools/labels.txt), chạy `java tools/PrepareLabels.java` trên máy có Verdana trước khi build.
- Nội dung động dùng Verdana nếu thiết bị có font này, nếu thiếu thì dùng DejaVu Sans. Khi có [giấy phép nhúng Verdana vào ứng dụng](https://www.myfonts.com/collections/verdana-font-microsoft-corporation?tab=licensing), đặt tệp ở `app/src/main/assets/fonts/verdana.ttf` và build lại để áp dụng cho cả phần Gemma sinh ra.

## Luồng âm thanh

Gradle đưa nguyên thư mục [SFX](SFX) vào assets. [Soundtrack.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Soundtrack.kt) chọn nhạc theo trạng thái của [Game.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Game.kt). [Playback.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Playback.kt) dùng Media3 ExoPlayer ở tốc độ 1× với hai kênh nhạc nền và hiệu ứng. Khi tạm dừng nhạc để dùng trợ giúp, app giữ nguyên bộ giải mã và tiếp tục phát khi đóng hộp thoại. [QuizRenderers.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/QuizRenderers.kt) để AudioTrack điều tiết dữ liệu theo đồng hồ thiết bị, với bộ đệm PCM tối thiểu 600 ms. Tốc độ đặt ở 1× và tính năng bỏ qua khoảng lặng được tắt. Khi phát chồng hai bản nhạc, tổng hệ số âm lượng tối đa là 0,96. Âm thanh có thể trễ khi máy quá tải. Các đoạn tự chuyển cảnh dựa trên sự kiện kết thúc bản nhạc. Nhật ký `QuizAudio` ghi thời gian phát và vị trí trên bản nhạc khi phát hoặc tạm dừng, cùng số lần cạn bộ đệm mà Media3 ghi nhận khi đóng kênh. Nhật ký `QuizCall` cho biết thời gian sinh và lượt nào dùng lời thoại của mô hình.

[Motion.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Motion.kt) điều khiển chuyển cảnh và hiệu ứng zoom theo từng hàng. Hàng câu hỏi xuất hiện trước, tiếp theo là [A–B](app/build/screens/enter-question.png) rồi [C–D](app/build/screens/enter-answers.png), cách nhau 235 ms. Mỗi hàng mất 480 ms để vào vị trí. Các đáp án nhận chạm khi hàng tương ứng đã vào vị trí. Hộp thoại xác nhận và trợ giúp không kích hoạt lại hiệu ứng.

| Trạng thái | Nội dung phát | Chuyển tiếp |
|---|---|---|
| Mở app | Intro.mp4, 21,27 giây | Tự vào sảnh hoặc bỏ qua |
| Sảnh và Tutorial | Explain The Game | Phát lặp liên tục qua hai màn hình |
| Đang tải | Welcome The Player | Phát một lần, tự vào câu 1 |
| Câu 1–5 | Cue chung lặp dưới hiệu ứng đúng câu 1–4. Câu 5 có hiệu ứng riêng | Chốt xong công bố ngay |
| Câu 6–15 | Move To khoảng 11 giây, Cue riêng từng câu lặp, Final Answer khoảng 18 giây | Ghép 6/11, 7/12, 8/13, 9/14, 10/15 cho chuyển câu và chốt |
| Trợ giúp | Bốn cặp Ping và nhạc chính trong Others/Lifelines | Hạ âm lượng cue ở câu 1–5, tạm dừng cue ở các câu sau. Hết 50:50 tự trở lại. Ba trợ giúp kia chờ người chơi xem kết quả |
| Dừng chơi | Others/Walk Away.mp3 | Công bố đáp án trước khi tổng kết |
| Công bố | Nhạc đúng theo câu, sai theo cặp trừ 10 và 15. Jackpot Winner hoặc Loser ở câu 15 | Hết nhạc hoặc bấm tiếp tục |
| Tổng kết | Session End | Về sảnh |

## Mô hình và kiểm soát chất lượng

**Play Offline** chọn ngẫu nhiên 5 câu khác nhau từ mỗi nhóm 200 câu. Cả vị trí câu trong nhóm và thứ tự 4 lựa chọn đều được đảo. Trong [questions.txt](app/src/main/assets/questions.txt), cột đầu ghi số thứ tự trước khi đảo, cột thứ hai là câu hỏi và cột thứ ba là đáp án đúng. 60 câu ban đầu được giữ lại. 540 câu mới được biên soạn theo chủ đề từ các lượt thi ở Mỹ, Anh, Nga và Việt Nam. [Bảng nguồn](docs/question-sources.md) ghi rõ các lượt chỉ có dữ liệu một phần.

[Studio.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Studio.kt) ưu tiên trợ giúp. Khi Gemma được bật, cả 15 câu ngoại tuyến đều có thể được diễn đạt lại với cùng bộ lựa chọn và đáp án. Khi chơi online, [Research.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/Research.kt) lấy một ví dụ cùng độ khó cho mỗi lần soạn câu nếu có ví dụ phù hợp. Gemma dùng ví dụ để tham khảo cách hỏi và dựa vào bài viết Wikipedia tiếng Anh để viết câu mới. Ứng dụng không huấn luyện lại trọng số mô hình. Câu trùng ngân hàng, lộ đáp án hoặc không qua bước giải độc lập sẽ bị loại.

Sau khi cập nhật ngân hàng, chạy `java tools/PrepareLabels.java` trên máy có Verdana trước khi đóng gói. Kiểm thử `englishLetteringAndLoop` kiểm tra ảnh chữ của từng câu và lựa chọn.

Câu chưa sẵn sàng hoặc không đạt kiểm tra dùng đề gốc. Trợ giúp có dữ liệu sai định dạng hoặc hết thời gian dùng mô phỏng Kotlin. Hộp trợ giúp cho biết phần mô phỏng do Gemma hay Kotlin thực hiện. Mô hình có thể sai cả khi tự giải lại.

Tệp [Gemma 4 E2B của LiteRT Community](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/ee5aff3ceb300961612fa38b314dd4ff8dfabea0) được giữ riêng khỏi APK và Git. [ModelFile.kt](app/src/main/kotlin/vn/group25/dinhtrithuc/ModelFile.kt) kiểm tra đúng 2.481.831.936 byte và SHA-256 `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415` trước khi đổi tên tệp tạm. Nếu chỉ có mã nguồn, có thể dùng chức năng tải trong app.

## Biên dịch và kiểm thử

Mở thư mục gốc trong Android Studio với JDK 21, SDK Platform 36 và Build Tools 35.0.0. Đường dẫn SDK của máy hiện tại nằm trong local.properties. Trên máy khác hãy để Android Studio đặt lại đường dẫn. Có thể chạy từ PowerShell.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

- APK nằm trong `app/build/outputs/apk/debug/`.
- [GameTest](app/src/test/kotlin/vn/group25/dinhtrithuc/GameTest.kt) kiểm tra thang thưởng, chọn đáp án, bộ đề, trợ giúp, lọc lỗi AI và định tuyến toàn bộ SFX.
- [ScreenTest](app/src/test/kotlin/vn/group25/dinhtrithuc/ScreenTest.kt) chạy Compose trên Robolectric API 35, tắt phát âm thanh và video. Ảnh nằm trong `app/build/screens/`.
- [ModelSmoke.kt](tools/ModelSmoke.kt) kiểm thử riêng 15 lượt sinh đề và ba trợ giúp với LiteRT-LM JVM 0.20.1 trên Windows. Bản JVM này cần Java 25. Chạy từ gốc dự án bằng `powershell -File tools/Test-Model.ps1` với các công cụ có sẵn trong thư mục .tools của máy này. Thêm tham số `-Online` để thử tra cứu Wikipedia cùng Gemma.
- Trước khi phân phối, cần kiểm tra trên máy thật việc phát video, chuyển âm thanh, dung lượng, RAM và tốc độ suy luận. Kiểm tra quyền sử dụng các tệp SFX, intro và điều kiện phân phối mô hình.
