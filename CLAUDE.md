# Chessena – app cờ vua Android (bài tập lớn môn Lập trình di động)

## Công nghệ
Kotlin, Jetpack Compose, MVVM (Screen → ViewModel/StateFlow → Repository/Engine),
Retrofit (Spring Boot :8080), Socket.IO client (Node :3001), DataStore.

## Luật cờ (KHÔNG được đổi khi chưa hỏi)
- Bàn cờ là Array<Array<String>>: "wp","bk"..., ô trống "__"; hàng 0 là phía Đen.
- Ván kết thúc khi ăn được Vua (giữ đúng luật bản web cũ).
- Logic port từ repo NamKhanh1811/Chess-Website (chess.tsx, ChessEngine.js).

## Quy tắc
- Sửa engine/ thì phải chạy `./gradlew test` và giữ tất cả test xanh.
- Sau khi sửa code, chạy `./gradlew :app:compileDebugKotlin` để kiểm tra lỗi biên dịch.
- Chữ hiển thị trên giao diện viết bằng tiếng Việt.
- Không sửa module của thành viên khác nếu không được yêu cầu.

## Phân công
- A: engine/, ui/screens/play, ChessBoard
- B: data/socket, ui/screens/online
- C: data/remote, auth, profile, ranking
- D: puzzle, learn, settings, home