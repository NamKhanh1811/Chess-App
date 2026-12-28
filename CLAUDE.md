# Chessena – app cờ vua Android (bài tập lớn môn Lập trình di động)

## Công nghệ
Java 11 + XML layout (View, không dùng Kotlin/Compose), MVVM (Activity/Fragment → ViewModel/LiveData → Repository/Engine),
Retrofit (Spring Boot :8080), Socket.IO client (Node :3001), SharedPreferences.

## Luật cờ (KHÔNG được đổi khi chưa hỏi)
- Bàn cờ là String[][]: "wp","bk"..., ô trống "__"; hàng 0 là phía Đen.
- Luật cờ vua chuẩn (FIDE): không được để Vua bị chiếu, chiếu hết = thắng, pat = hoà,
  bắt Tốt qua đường, nhập thành đúng luật, hoà do thiếu quân / 50 nước / lặp thế 3 lần.
- Vua không bao giờ bị ăn (đã đổi từ luật cũ "ăn Vua là thắng" theo yêu cầu của nhóm).
- Server online (`server/socket/ChessEngine.js`) phải dùng cùng luật này, nếu không hai bên sẽ lệch nhau;
  sửa nó thì chạy `npm test` trong `server/socket`.

## Quy tắc
- Sửa engine/ thì phải chạy `./gradlew test` và giữ tất cả test xanh.
- Sau khi sửa code, chạy `./gradlew :app:compileDebugJavaWithJavac` để kiểm tra lỗi biên dịch.
- Chữ hiển thị trên giao diện viết bằng tiếng Việt.
- Không sửa module của thành viên khác nếu không được yêu cầu.

## Phân công (nhóm 2 người)
- Thành viên 1 (chơi offline): engine/, ui/screens/play, ChessBoardView, puzzle, learn, settings, home
- Thành viên 2 (online và server): data/socket, data/remote, ui/screens/online, auth, profile, ranking, server/
