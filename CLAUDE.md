# Chessena – app cờ vua Android (bài tập lớn môn Lập trình di động)

## Công nghệ
Java 11 + XML layout (View, không dùng Kotlin/Compose), MVVM (Activity/Fragment → ViewModel/LiveData → Repository/Engine),
Retrofit (Spring Boot :8080), Socket.IO client (Node :3001), SharedPreferences.

## Luật cờ (KHÔNG được đổi khi chưa hỏi)
- Bàn cờ là String[][]: "wp","bk"..., ô trống "__"; hàng 0 là phía Đen.
- Ván kết thúc khi ăn được Vua (giữ đúng luật bản web cũ).
- Logic port từ repo NamKhanh1811/Chess-Website (chess.tsx, ChessEngine.js).

## Quy tắc
- Sửa engine/ thì phải chạy `./gradlew test` và giữ tất cả test xanh.
- Sau khi sửa code, chạy `./gradlew :app:compileDebugJavaWithJavac` để kiểm tra lỗi biên dịch.
- Chữ hiển thị trên giao diện viết bằng tiếng Việt.
- Không sửa module của thành viên khác nếu không được yêu cầu.

## Phân công
- A: engine/, ui/screens/play, ChessBoardView
- B: data/socket, ui/screens/online
- C: data/remote, auth, profile, ranking
- D: puzzle, learn, settings, home