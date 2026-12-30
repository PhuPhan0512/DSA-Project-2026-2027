# Responsive Text Editor and Search Core

Đồ án DSA A07 dùng Java 17 và Swing. Editor hỗ trợ chèn, xóa, thay vùng chọn, hoàn tác/làm lại và tìm kiếm trong văn bản. Giao diện hiển thị số liệu của lõi chỉnh sửa và tìm kiếm trong lúc thao tác.

![Giao diện editor với tài liệu mẫu và bảng Live metrics](docs/editor-preview.png)

Vùng soạn thảo hiển thị số dòng và đánh dấu dòng hiện tại. Thanh tìm kiếm hiển thị vị trí kết quả đang chọn. Bảng **Live metrics** hiển thị kích thước tài liệu, lịch sử chỉnh sửa và chi phí của thao tác gần nhất.

## Chạy project

Cài JDK 17 trở lên và mở terminal trong thư mục chứa README.

```powershell
.\build.ps1 run
```

Nếu PowerShell chặn script, có thể chạy bằng lệnh sau.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 run
```

### Maven trên Windows, macOS và Linux

```sh
mvn package
java -jar target/responsive-text-editor.jar
```

Trong IDE, chọn JDK 17 và chạy lớp `editor.Main`. Nếu máy chỉ có JDK và PowerShell, `.\build.ps1 build` tạo JAR tại `build/responsive-text-editor.jar`.

## Điều khiển

| Tác vụ | Cách thực hiện |
|---|---|
| Sửa văn bản | Gõ tại con trỏ, dùng Backspace/Delete, hoặc bôi đen rồi gõ để thay vùng chọn. |
| Hoàn tác và làm lại | **Undo** / **Redo**, hoặc `Ctrl+Z` / `Ctrl+Y` trên Windows. Undo khôi phục cả con trỏ và hướng vùng chọn. Một sửa đổi mới sau Undo xóa nhánh Redo. |
| Tìm kiếm | Nhập từ vào **Find** hoặc dùng `Ctrl+F`. Bấm **Find next**, Enter trong ô tìm kiếm hoặc `F3` để chuyển tiếp, quay về đầu khi tới cuối. Kết quả tự cập nhật sau khi sửa. Tìm kiếm phân biệt hoa thường và đếm cả kết quả chồng lấn. Giao diện tô kết quả trong vùng đang nhìn thấy, tối đa 700 lần tô cùng lúc. |
| Mở và lưu | **Open**, **Save**, **Save as** xử lý tệp văn bản UTF-8. Editor hỏi lưu nếu đổi tài liệu đang sửa. |
| Mở kịch bản mẫu | **Short demo** mở ví dụ của đề. **100k demo** tạo tài liệu 100.000 đơn vị UTF-16. **Start**, **Middle**, **End** di chuyển con trỏ để thử sửa ở từng vùng. |

## Demo khoảng 4 phút

1. Chọn **Short demo**, gõ `alpha` vào **Find**. Hai kết quả ở offset `0` và `11`. Sao chép `gamma`, bôi đen `beta` rồi dán bằng `Ctrl+V` để tạo một thao tác thay vùng chọn. Văn bản thành `alpha gamma alpha` và lần xuất hiện thứ hai chuyển sang offset `12`. Dùng **Find next** để lần lượt xem các vị trí.
2. Bấm **Undo**. Văn bản trở về `alpha beta alpha` và vùng chọn `beta` được khôi phục. Bấm **Redo** để áp lại thay đổi. Undo thêm một lần rồi gõ từ mới để minh họa nhánh Redo bị xóa.
3. Chọn **100k demo**. Tìm lại `alpha`, rồi bấm **Start**, **Middle** và **End**. Ở mỗi vị trí, thử chèn hoặc xóa một đoạn ngắn và nhìn số **Piece visits**, **Nodes built**, **Extracted units** và thời gian thực thi. Bấm **Find next** sau khi sửa để kiểm tra kết quả dùng vị trí mới.
4. Mở CSV benchmark và so sánh p95 tại đầu, giữa và cuối tài liệu. Chỉ ra các hàng Undo, Redo và Search. Giải thích vì sao mỗi lần sửa chỉ tổ chức lại một phần cây, còn tìm tất cả kết quả phải quét văn bản.

## Kiểm thử và benchmark

```powershell
.\build.ps1 test
.\build.ps1 benchmark
```

Tương đương với `java -jar <jar> --test` và `java -jar <jar> --benchmark build/benchmark.csv`. Bộ kiểm tra bao gồm ví dụ `alpha beta alpha`, vùng chọn ngược, Unicode, tìm kiếm qua ranh giới mảnh, thao tác ngẫu nhiên và khôi phục lịch sử.

Benchmark phát lại 10.000 thao tác hỗn hợp trên tài liệu 100.000 đơn vị UTF-16, sau đó undo và redo toàn bộ. Mô hình tham chiếu dùng `StringBuilder`. Chương trình kiểm tra độ dài và trạng thái con trỏ sau mỗi thao tác, so sánh toàn văn ở mỗi mốc 100 thao tác và cuối mỗi lượt, rồi đối chiếu 30 lần tìm với `String.indexOf`. CSV ghi số phép đo, trung bình, p95, số lượt thăm mảnh, số đơn vị trích ra cho lịch sử và dung lượng văn bản của lịch sử. Số liệu benchmark đo lõi và mô hình tham chiếu, tách khỏi chi phí vẽ và cập nhật của Swing.

## Cấu trúc thư mục

| Đường dẫn | Nội dung |
|---|---|
| `src/main/java/editor/` | Lõi chỉnh sửa, tìm kiếm, giao diện Swing, bộ kiểm thử và benchmark. |
| `docs/editor-preview.png` | Ảnh giao diện dùng trong README. |
| `pom.xml`, `build.ps1` | Cấu hình Maven và script build trực tiếp bằng JDK trên Windows. |

## Thiết kế và phân công

| Thành viên | Phần phụ trách |
|---|---|
| TV1 | `PieceBuffer` và `EditorModel`. Lưu văn bản bằng mảnh tham chiếu tới chuỗi bất biến, dùng implicit treap để tách/nối và lưu lịch sử theo thao tác. |
| TV2 | `EditorFrame` và `SearchController`. Gắn thao tác Swing với lõi, xử lý file, điều hướng và tô kết quả. |
| TV3 | `TextSearch`, `Verification`, `Benchmark`. Cài KMP, đối chiếu kết quả và chuẩn bị demo. |

Lõi nhận offset theo đơn vị UTF-16 của Java, giống vị trí con trỏ Swing. Các mảnh trỏ tới văn bản gốc hoặc khối được chèn. Một lần sửa tạo lại những nút cây bị ảnh hưởng. Undo/redo lưu phần bị xóa và phần được chèn cùng trạng thái con trỏ. Chỉ số **History payload** quy đổi phần văn bản lưu trong hai ngăn lịch sử sang hai byte mỗi đơn vị UTF-16. Chỉ số này mô tả tải dữ liệu, còn heap thật phụ thuộc JVM, nút cây, Swing và các đối tượng lịch sử.

Tìm kiếm dùng KMP đi qua các mảnh của một bản chụp bất biến và chạy ở luồng nền. Khi người dùng đổi truy vấn hoặc tài liệu, kết quả cũ bị hủy hoặc bỏ qua. Chế độ tìm kiếm hiển thị số phép so sánh khi quét văn bản.

## Đưa lên GitHub

Tạo repository trống và thay URL mẫu bằng URL repo của nhóm.

```sh
git init -b main
git add .
git commit -m "Implement A07 responsive text editor"
git remote add origin https://github.com/YOUR-TEAM/responsive-text-editor.git
git push -u origin main
```

`.gitignore` loại JAR, CSV benchmark và cấu hình IDE sinh ra trong quá trình build.
