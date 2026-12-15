<div align="center">

<img src="backend/FixNear/FixNear/wwwroot/images/logo.png" alt="FixNear logo" width="120" />

# FixNear

### 🔧 Tìm dịch vụ sửa chữa gần bạn

**Nền tảng số hóa trọn vòng đời sửa chữa — từ tìm kiếm, đặt lịch, báo giá minh bạch đến nghiệm thu, thanh toán và bảo hành.**

![.NET](https://img.shields.io/badge/.NET-10.0-512BD4?logo=dotnet&logoColor=white)
![ASP.NET Core](https://img.shields.io/badge/ASP.NET%20Core-API%20%2B%20MVC-5C2D91?logo=dotnet&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![SQL Server](https://img.shields.io/badge/SQL%20Server-74%20b%E1%BA%A3ng-CC2927?logo=microsoftsqlserver&logoColor=white)
![Gemini](https://img.shields.io/badge/AI-Google%20Gemini-4285F4?logo=googlegemini&logoColor=white)
![SignalR](https://img.shields.io/badge/Realtime-SignalR-0078D4)
![Firebase](https://img.shields.io/badge/Push-Firebase%20FCM-FFCA28?logo=firebase&logoColor=black)
![JWT](https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white)

</div>

---

## 📑 Mục lục

- [Giới thiệu](#-giới-thiệu)
- [FixNear trong những con số](#-fixnear-trong-những-con-số)
- [Tác nhân & phân quyền](#-tác-nhân--phân-quyền)
- [Chức năng chính](#-chức-năng-chính)
- [Vòng đời một yêu cầu sửa chữa](#-vòng-đời-một-yêu-cầu-sửa-chữa)
- [Điểm nhấn kỹ thuật](#-điểm-nhấn-kỹ-thuật)
- [Kiến trúc hệ thống](#-kiến-trúc-hệ-thống)
- [Công nghệ sử dụng](#-công-nghệ-sử-dụng)
- [Cấu trúc thư mục](#-cấu-trúc-thư-mục)
- [Hướng dẫn cài đặt](#-hướng-dẫn-cài-đặt)
- [Cấu hình](#-cấu-hình)
- [API & Postman](#-api--postman)
- [Kiểm thử](#-kiểm-thử)
- [Tài liệu & thiết kế](#-tài-liệu--thiết-kế)
- [Thành viên](#-thành-viên)

---

## 🎯 Giới thiệu

Khi thiết bị điện, nước, điện tử hay điện lạnh trong nhà gặp sự cố, việc tìm thợ uy tín thường dựa vào truyền miệng hoặc mạng xã hội thiếu xác thực. Tiếp nhận yêu cầu, trao đổi tình trạng, hẹn lịch, thương lượng giá và theo dõi tiến độ đều làm thủ công qua điện thoại và tin nhắn rời rạc — khách khó kiểm soát chi phí, cửa hàng khó điều phối nhân sự.

**FixNear** là cầu nối số giữa **khách hàng – cửa hàng – kỹ thuật viên**:

- 📍 Khách hàng tìm dịch vụ và cửa hàng **gần mình nhất**, xem bảng giá, đánh giá thật.
- 🤖 **Trợ lý AI** chẩn đoán sơ bộ sự cố và gợi ý đúng dịch vụ cần đặt.
- 🧾 **Báo giá minh bạch, có phiên bản** — khách duyệt hoặc từ chối trước khi thợ sửa.
- 👷 Cửa hàng **điều phối thợ, lịch hẹn, ca làm việc** ngay trên hệ thống.
- 💳 Thanh toán tiền mặt / chuyển khoản, **hóa đơn, bảo hành, khiếu nại, đánh giá** trong cùng một nơi.

Hệ thống gồm **ứng dụng Android**, **REST API**, **cổng Web quản trị theo vai trò** và **cơ sở dữ liệu SQL Server**, dùng chung một lõi nghiệp vụ.

---

## 📊 FixNear trong những con số

| | | | |
|:-:|:-:|:-:|:-:|
| **4** vai trò người dùng | **260+** REST endpoint | **48** API controller | **74** bảng SQL Server |
| **78** màn hình Android | **89** layout XML | **94** Razor view | **75** entity / **33** enum |
| **90** request Postman | **22** nhóm tra cứu của chatbot | **11** trạng thái yêu cầu | **36** file kiểm thử |

---

## 👥 Tác nhân & phân quyền

| Vai trò | Mã | Mô tả |
|---|:-:|---|
| 🧑 **Customer** — Khách hàng | `1` | Tìm dịch vụ, tạo yêu cầu, duyệt báo giá, nghiệm thu, thanh toán, đánh giá, yêu cầu bảo hành |
| 🏪 **Manager** — Chủ/Quản lý cửa hàng | `2` | Tiếp nhận yêu cầu, phân công thợ, quản lý dịch vụ – giá – lịch – doanh thu |
| 👷 **Technician** — Kỹ thuật viên | `3` | Nhận việc, khảo sát, lập báo giá, sửa chữa, báo hoàn thành |
| 🛡️ **Admin** — Quản trị nền tảng | `4` | Duyệt cửa hàng/thợ, quản lý danh mục, phí nền tảng, khiếu nại, nhật ký hoạt động |

Trong một cửa hàng, thành viên còn có vai trò nội bộ **Owner / Manager / Staff**. Một kỹ thuật viên có thể làm việc cho **nhiều cửa hàng** thông qua lời mời.

---

## ✨ Chức năng chính

<details open>
<summary><b>🧑 Khách hàng</b></summary>

- Đăng ký, xác thực email bằng **OTP**, quản lý hồ sơ và **sổ địa chỉ** (địa chỉ mặc định, tọa độ tự động)
- Tìm dịch vụ theo **từ khóa / danh mục**, xem chi tiết dịch vụ và các cửa hàng cung cấp
- **Tìm cửa hàng gần bạn** theo bán kính (0,1 – 100 km, mặc định 20 km), sắp xếp theo khoảng cách
- Xem hồ sơ cửa hàng: ảnh, bảng giá dịch vụ, đánh giá cộng đồng
- **Chẩn đoán sự cố bằng AI** → gợi ý tối đa 5 dịch vụ phù hợp
- Tạo **yêu cầu sửa chữa** kèm mô tả, ảnh thực tế, địa chỉ; xem **phí di chuyển dự kiến** trước khi gửi
- Theo dõi **tiến độ theo từng bước** (stepper / timeline)
- **Duyệt hoặc từ chối báo giá**, xem lịch sử các phiên bản báo giá
- **Lịch hẹn:** đồng ý, đề xuất đổi lịch hoặc hủy
- Thanh toán **tiền mặt / chuyển khoản**, xem hóa đơn chi tiết
- **Đánh giá** dịch vụ kèm hình ảnh; xem lại các đánh giá của mình
- Gửi **yêu cầu bảo hành**, **khiếu nại**
- Nhắn tin với cửa hàng (kèm ảnh), nhận **thông báo đẩy**

</details>

<details open>
<summary><b>🏪 Chủ / Quản lý cửa hàng</b></summary>

- Đăng ký cửa hàng, nộp **hồ sơ xác minh**, chờ Admin phê duyệt; chuyển nhượng hoặc đóng cửa hàng
- Quản lý hồ sơ, **logo, bộ ảnh** (đặt ảnh chính), thông tin vận hành
- Quản lý **dịch vụ và bảng giá** (bật/tắt từng dịch vụ), **hạng mục sửa chữa và linh kiện**
- **Tiếp nhận hoặc từ chối** yêu cầu (kèm lý do); tìm kiếm / lọc yêu cầu theo cửa hàng
- **Phân công và điều phối lại** kỹ thuật viên; tạo / hủy **lịch sửa chữa**; quản lý **ca làm việc**
- **Mời kỹ thuật viên**, quản lý thành viên và phân quyền nội bộ; kích hoạt tài khoản quản lý
- Thiết lập **phí di chuyển**, **chính sách bảo hành** theo từng dịch vụ / hạng mục, **tài khoản ngân hàng** nhận tiền
- **Xác nhận thanh toán** (tiền mặt / chuyển khoản), nghiệm thu hoàn thành
- Xem **báo cáo doanh thu**, phản hồi đánh giá của khách
- **Đề xuất bổ sung danh mục** dịch vụ lên Admin; xử lý yêu cầu bảo hành và khiếu nại

</details>

<details open>
<summary><b>👷 Kỹ thuật viên</b></summary>

- Nhận hoặc từ chối phân công (bắt buộc nêu lý do khi từ chối)
- Nhận **lời mời gia nhập cửa hàng**, làm việc cho nhiều cửa hàng
- Xem **lịch làm việc** và lịch sắp tới
- **Khảo sát** tại nhà khách → lập **báo cáo khảo sát**
- Lập **báo giá nhiều hạng mục** (dịch vụ / linh kiện), lưu nháp rồi gửi khách
- **Sửa chữa:** bắt đầu, ghi nhận **linh kiện sử dụng**, báo hoàn thành
- Kiểm tra và xử lý **bảo hành** (khảo sát, bắt đầu, hoàn thành)
- Hồ sơ chuyên môn, **xác minh kỹ năng**, xem đánh giá nhận được
- Chat nhóm theo công việc, xem hóa đơn và thanh toán

</details>

<details open>
<summary><b>🛡️ Quản trị viên</b></summary>

- **Dashboard** tổng quan hệ thống
- **Duyệt / từ chối** hồ sơ đăng ký cửa hàng và kỹ thuật viên
- Quản lý **danh mục chuẩn:** nhóm dịch vụ, dịch vụ, hạng mục sửa chữa
- Duyệt **đề xuất danh mục** từ các cửa hàng
- Cấu hình **phí nền tảng**, xác nhận **đối soát phí**
- Giải quyết **khiếu nại**
- Tra cứu người dùng, cửa hàng, kỹ thuật viên; xem **nhật ký hoạt động** và audit log

</details>

---

## 🚀 Điểm nhấn kỹ thuật

### 🤖 Trợ lý AI (Google Gemini) — thiết kế để *không bịa*
- **Chatbot theo vai trò** lưu lịch sử hội thoại, tra cứu hồ sơ nghiệp vụ thật (yêu cầu, lịch hẹn, báo giá, hóa đơn, bảo hành, doanh thu, khiếu nại…) qua **22 nhóm tra cứu**.
- **Backend tự nhận diện ý định và ID**, không để AI tự suy đoán mã hồ sơ.
- **Gợi ý dịch vụ:** AI chỉ *xếp hạng* các dịch vụ đã lấy từ database; đầu ra bắt buộc theo **JSON schema** và mọi ID được **đối chiếu lại với DB**. AI không được tự sinh ID, giá hay cửa hàng; dữ liệu đầu vào luôn được coi là dữ liệu, không phải chỉ dẫn.
- AI **tắt mặc định** — hệ thống vẫn chạy đầy đủ nghiệp vụ khi chưa cấu hình khóa.

### 💬 Thời gian thực & thông báo
- Nhắn tin giữa khách – cửa hàng – thợ qua **SignalR** (`/hubs/chat`), hỗ trợ **gửi ảnh**, đếm tin chưa đọc.
- **Push notification (Firebase FCM)** do worker nền xử lý; thiết bị đăng ký / hủy qua API.
- **Worker cảnh báo lịch hẹn quá hạn** quét mỗi phút, chỉ thông báo một lần cho mỗi lịch.

### 📍 Định vị
- Tìm cửa hàng theo bán kính và khoảng cách thực; tự **chuyển địa chỉ thành tọa độ** (LocationIQ).

### 💰 Tài chính minh bạch
- Báo giá **có phiên bản** và lịch sử thay đổi; hóa đơn chi tiết theo từng dòng.
- Phí di chuyển theo cửa hàng, **phí nền tảng** do Admin cấu hình, **đối soát** phí có xác nhận.

### 🔐 Bảo mật
- **JWT** (access token ngắn hạn 15 phút) + **refresh session**, đăng xuất một thiết bị hoặc toàn bộ thiết bị; cổng Web dùng cookie `HttpOnly`.
- Phân quyền theo vai trò **và** kiểm tra quyền truy cập theo từng cửa hàng / tài nguyên.
- **OTP email** khi đăng ký và khi đổi mật khẩu / email / số điện thoại; kiểm tra **mật khẩu mạnh**.
- **Rate limiting** cho các điểm nhạy cảm: chatbot (8 lượt/phút), gợi ý AI (15 lượt/phút), làm mới phiên, upload ảnh, kích hoạt quản lý.
- Token được lưu dạng **băm**; **nhật ký hoạt động** ghi lại qua middleware audit.
- Backend **từ chối khởi động** nếu `Jwt:Key` ngắn hơn 32 ký tự.

---

## 🛠️ Công nghệ sử dụng

| Lớp | Công nghệ |
|---|---|
| **Mobile** | Kotlin · Android (minSdk 24, targetSdk 37) · XML + ViewBinding · Material Design · Retrofit + Gson · Glide · RecyclerView · Firebase Cloud Messaging |
| **Backend** | C# · .NET 10 · ASP.NET Core Web API + MVC (Razor, Areas) · Entity Framework Core 10 · SignalR · JWT Bearer · Swagger / OpenAPI · MailKit · Hosted Services |
| **Database** | Microsoft SQL Server (collation `Vietnamese_CI_AS`, `READ_COMMITTED_SNAPSHOT`) — 74 bảng, 71 index, trigger / stored procedure |
| **Dịch vụ ngoài** | Google Gemini · LocationIQ · Firebase Cloud Messaging · SMTP |
| **Công cụ** | Git / GitHub · Android Studio · Visual Studio · SSMS · Postman · Figma · Trello |

---

## 📁 Cấu trúc thư mục

```text
FixNear/
├── backend/FixNear/FixNear/          # ASP.NET Core 10 (REST API + Web Portal)
│   ├── Features/                     # Module nghiệp vụ: Auth, Repairs, Quotes, Payments, Warranties, Chatbot...
│   │   └── <Module>/                 #   Controllers · DTOs · Interfaces · Services
│   ├── Domain/                       # Models (75 entity) & Enums
│   ├── Infrastructure/               # AI (Gemini) · Geocoding · Security · Middleware · Persistence (EF Core)
│   ├── Areas/                        # Cổng Web: Admin · Customer · Manager · Technician
│   ├── Views/ · wwwroot/             # Razor views, CSS, JavaScript
│   └── Program.cs
├── mobile/FixNear/                   # Ứng dụng Android (Kotlin)
│   └── app/src/main/java/com/example/fixnear/
│       ├── core/                     #   network · session · push · ui · validation
│       ├── data/                     #   api (Retrofit) · dto · repository · payload
│       └── features/                 #   auth · customer · manager · partner · technician · shared
├── database/
│   ├── FixNearDB.sql                 # Cấu trúc CSDL: bảng, ràng buộc, index, trigger, stored procedure
│   └── DataFixNear.sql               # Dữ liệu tĩnh: tỉnh/thành, phường/xã, danh mục...
├── docs/                             # Phân tích nghiệp vụ · ERD · Thiết kế giao diện
└── postman/                          # Bộ sưu tập API (90 request)
```

---

## ⚙️ Hướng dẫn cài đặt

### Yêu cầu

- [.NET 10 SDK](https://dotnet.microsoft.com/download)
- SQL Server hoặc **LocalDB** (đi kèm Visual Studio) + SSMS
- Android Studio (bản hỗ trợ Android Gradle Plugin 9.3) và emulator hoặc thiết bị thật
- *(Tùy chọn)* khóa Gemini, LocationIQ, dự án Firebase

### 1️⃣ Cơ sở dữ liệu

Mở **SSMS** và chạy **lần lượt, mỗi file trong một cửa sổ query mới**:

1. `database/FixNearDB.sql` — tạo database `FixNearDB` cùng toàn bộ cấu trúc
2. `database/DataFixNear.sql` — nạp dữ liệu tĩnh

> ℹ️ Script chỉ chạy trên database **chưa tồn tại** và sẽ dừng để không ghi đè dữ liệu cũ. Dữ liệu tĩnh **không** kèm tài khoản mẫu — hãy tạo tài khoản ở bước 2.

### 2️⃣ Backend

```powershell
cd backend/FixNear/FixNear

# Bắt buộc: khóa ký JWT (tối thiểu 32 ký tự ngẫu nhiên)
dotnet user-secrets set "Jwt:Key" "<chuoi-ngau-nhien-tu-32-ky-tu-tro-len>"

# Cần để gửi OTP đăng ký (Gmail: dùng App Password)
dotnet user-secrets set "EmailSettings:SenderEmail" "you@gmail.com"
dotnet user-secrets set "EmailSettings:Username"    "you@gmail.com"
dotnet user-secrets set "EmailSettings:Password"    "<app-password>"

# Chỉ khi không dùng LocalDB mặc định
dotnet user-secrets set "ConnectionStrings:DefaultConnection" "<connection-string>"
```

**Tạo tài khoản Admin đầu tiên:**

```powershell
$env:FIXNEAR_ADMIN_EMAIL    = "admin@example.com"
$env:FIXNEAR_ADMIN_PASSWORD = "<mat-khau-toi-thieu-12-ky-tu>"
$env:FIXNEAR_ADMIN_NAME     = "Quản trị FixNear"   # tùy chọn
dotnet run -- --create-admin
```

**Chạy server:**

```powershell
dotnet run --launch-profile http
```

| | Địa chỉ |
|---|---|
| Web Portal | `http://localhost:5150` |
| Swagger UI *(chỉ môi trường Development)* | `http://localhost:5150/swagger` |

> Server lắng nghe trên `0.0.0.0:5150` để điện thoại thật cùng mạng LAN kết nối được. Nhớ cho phép cổng **5150** qua tường lửa.

### 3️⃣ Ứng dụng Android

1. Mở thư mục `mobile/FixNear` bằng **Android Studio**, chờ Gradle sync.
2. Trỏ ứng dụng tới backend bằng thuộc tính `fixnear.apiBaseUrl` (**phải kết thúc bằng `/`**):

```bash
# Emulator (10.0.2.2 chính là localhost của máy chủ)
./gradlew assembleDebug -Pfixnear.apiBaseUrl=http://10.0.2.2:5150/

# Điện thoại thật: dùng IP LAN của máy chạy backend
./gradlew assembleDebug -Pfixnear.apiBaseUrl=http://192.168.1.10:5150/
```

Hoặc đặt cố định trong `gradle.properties`:

```properties
fixnear.apiBaseUrl=http://10.0.2.2:5150/
```

> 🔓 Bản **debug** cho phép HTTP; bản **release** yêu cầu HTTPS.
> 🔔 Muốn dùng push notification: đặt `google-services.json` (tải từ Firebase Console) vào `mobile/FixNear/app/`. Không có tệp này, ứng dụng vẫn chạy bình thường.

---

## 🔧 Cấu hình

Cấu hình nhạy cảm **không** được commit — đặt qua **User Secrets** hoặc **biến môi trường** (ví dụ `Jwt__Key`).

| Khóa | Bắt buộc | Ý nghĩa |
|---|:-:|---|
| `ConnectionStrings:DefaultConnection` | — | Mặc định LocalDB: `(localdb)\MSSQLLocalDB`, database `FixNearDB` |
| `Jwt:Key` | ✅ | Khóa ký JWT, tối thiểu 32 ký tự |
| `Jwt:ExpireMinutes` | — | Thời hạn access token (mặc định 15 phút) |
| `EmailSettings:*` | ✅ | SMTP gửi OTP (`SmtpServer`, `Port`, `SenderEmail`, `Username`, `Password`) |
| `AiSuggestion:Enabled` · `ApiKey` · `Model` | — | Bật chatbot và gợi ý dịch vụ bằng Gemini (mặc định **tắt**) |
| `LocationIQ:ApiKey` | — | Chuyển địa chỉ thành tọa độ |
| `Push:Enabled` · `ProjectId` · `ClientEmail` · `PrivateKey` | — | Gửi push qua FCM (mặc định **tắt**) |
| `FIXNEAR_ADMIN_EMAIL` · `_PASSWORD` · `_NAME` | — | Chỉ dùng khi chạy `--create-admin` |

---

## 📮 API & Postman

- **263 endpoint** REST, chia theo module: `auth`, `customers`, `shops`, `manager`, `technician`, `quotes`, `invoices`, `payments`, `warranties`, `complaints`, `fees`, `revenue`, `notifications`, `conversations`, `chatbot`, `admin`…
- Xác thực bằng header `Authorization: Bearer <JWT>`; quyền hạn theo vai trò `1–4`.
- **Swagger UI** có sẵn ở môi trường Development, hỗ trợ nhập Bearer token.
- Import `postman/FixNear.postman_collection.json` — **90 request** trong 9 nhóm: *Auth, AccountSecurity, Customer, Customer Search, Shop, Technician, Schedule, Messaging, Notification*. Base URL mặc định `http://localhost:5150`; đăng nhập qua nhóm **Auth** rồi dán JWT nhận được vào biến token tương ứng.

---

## 🧪 Kiểm thử

```bash
cd mobile/FixNear

./gradlew testDebugUnitTest            # 22 file unit test
./gradlew connectedDebugAndroidTest    # 14 file UI test (cần emulator/thiết bị)
```

Phạm vi kiểm thử gồm: hợp đồng API và DTO, xử lý lỗi mạng và `AuthInterceptor`, phân trang danh mục, quy tắc bảo hành, chính sách báo giá, chính sách thao tác phân công, định tuyến push, `CatalogViewModel`, cùng các bài UI test theo luồng nghiệp vụ của từng vai trò.

---

## 📚 Tài liệu & thiết kế

| Tài liệu | Vị trí |
|---|---|
| Báo cáo phân tích yêu cầu & nghiệp vụ | [`docs/Description/PhanTichNghiepVu.docx`](docs/Description/PhanTichNghiepVu.docx) |
| Sơ đồ thực thể quan hệ (ERD) | [`docs/ERDDesign/ERD.png`](docs/ERDDesign/ERD.png) |
| Thiết kế giao diện (Figma) | [`docs/MobileDesign/`](docs/MobileDesign) |

<details>
<summary><b>🗂️ Sơ đồ ERD</b></summary>

![ERD](docs/ERDDesign/ERD.png)

</details>

<details>
<summary><b>🎨 Thiết kế giao diện</b></summary>

**Khách hàng**

![Customer](docs/MobileDesign/customer.png)

**Cửa hàng**

![Shop](docs/MobileDesign/shop.png)

**Kỹ thuật viên**

![Technician](docs/MobileDesign/technician.png)

</details>

---

## 👨‍💻 Thành viên

Đồ án học phần **Lập trình trên di động** — Khoa Công nghệ số, Trường Đại học Sư phạm Kỹ thuật.

| STT | Họ và tên | MSSV |
|:-:|---|---|
| 1 | Quách Nhật Phương | 2415053122336 |
| 2 | Lê Văn Thịnh | 2415053122340 |
| 3 | Phạm Thanh Tiến | 2415053122341 |

**Lớp học phần:** 126LTTD01 · **Giảng viên hướng dẫn:** Đỗ Phú Huy

---

<div align="center">

⭐ Nếu thấy dự án hữu ích, hãy tặng repo một **Star** nhé!

**FixNear** — *Tìm dịch vụ sửa chữa gần bạn* 🔧

</div>