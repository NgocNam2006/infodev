# InfoDev — Thông tin thiết bị (`v1.3.4.3`)

**InfoDev** (`com.infodev`) là ứng dụng Android Native viết bằng **Kotlin**, **Jetpack Compose (Material 3)** và **Jetpack Glance**, sử dụng ngôn ngữ thiết kế **Bento 3.0** (`Bento 3.0 / Glassmorphism / Cyber Dot-Matrix`), hỗ trợ **Tối / Sáng / Hệ thống / Material You (Monet)**, **Floating Bottom Bar**, **Bản đồ nhiệt độ**, **Biểu đồ tương tác chạm-kéo** và **10 Widget màn hình chính**.

- **Website chính thức**: [https://ngocnam2006.github.io/infodev](https://ngocnam2006.github.io/infodev)
- **Tải APK chính thức**: [GitHub Releases](https://github.com/NgocNam2006/infodev/releases)

---

## Tính năng nổi bật (12 Tab trong Menu `☰`)

1. **Tổng quan**: Tên máy thương mại, ô **Mã máy** & **Serial Fastboot** (qua Shizuku/Root, chạm để sao chép), ROM & Base, thời gian hoạt động (`d/h/m/s`), RAM, Lưu trữ, CPU Telemetry, Pin, Mạng, Màn hình và Ứng dụng.
2. **Phần cứng**: Tách riêng **Tên CPU** & **Mã CPU** (Snapdragon / Dimensity / Exynos...), cụm nhân CPU, **GPU** từ `GL_RENDERER` (Vulkan/OpenGL ES), Màn hình (Hz, ppi, HDR), RAM/ZRAM, Bluetooth, Audio/Video Codecs, NFC/UWB/USB/Sinh trắc học.
3. **Giám sát hệ thống (`0.5s/lần`)**: Biểu đồ nhật ký thời gian thực theo 6 khung thời gian **`1m, 2m, 5m, 10m, 15m, 30m`** cho CPU (Theo cụm / Theo lõi), GPU, Bộ nhớ, Pin, Mạng và Nhiệt độ.
4. **Pin & Sạc (Charging Curve Lab)**: %, nhiệt độ pin, dòng điện (mA), điện áp (V), công suất (W), dung lượng thiết kế/thực tế, chu kỳ sạc và **Phòng Lab Đường cong Sạc** theo thời gian thực.
5. **Mạng & SIM**: Wi-Fi (SSID, BSSID, tần số, kênh, chuẩn, DHCP, IPv4/IPv6) và Di động / Dual SIM.
6. **Cảm biến & Nhiệt độ**: Toàn bộ cảm biến HAL + giá trị trực tiếp (`X/Y/Z`, `lux`, `°C`...) và **Thermal Zones** (`/sys/class/thermal/thermal_zone*`).
7. **Máy ảnh**: Camera2 API + nhận diện **Quad-Bayer 4-in-1** (`50 MP`, `20 MP`...), tách rõ **Cảm biến gốc (Max Res)** và **Megapixel hiệu dụng**.
8. **Ứng dụng**: Danh sách ứng dụng đã cài, tìm kiếm theo tên/package, phân loại game (`CATEGORY_GAME`), dung lượng APK và công tắc **Hiện/Ẩn ứng dụng hệ thống**.
9. **Kiểm tra, Inspector Máy cũ & Stress Lab (`v1.0`)**: Quy trình **Kiểm tra Máy cũ 7 bước** có chấm điểm 0–100 & xuất phiếu, bài test **CPU Thermal Throttling (`15s / 60s`)**, test điểm chết, đa chạm kèm **Touch Sampling Rate (Hz)**, rung, đèn pin, loa, tiệm cận và **Cửa sổ nổi Pro (HUD)**.
10. **Game Hub & Không gian trò chơi (Game Space 1.0)**:
    - **Không gian trò chơi (Overlay cạnh trái)**: Thanh mép trái đổi màu/nhịp thở theo chế độ, kính trượt lò xo, 12 hiệu ứng trực quan + xúc giác, tự bật/tắt theo game và tự động áp dụng **Chế độ mặc định** trong hồ sơ từng game (`Cân bằng • Boost ⚡ • Ultra 🔥`).
    - **Tổng kết Sau Trận (Post-Match Card)**: Thẻ nổi tự hiện khi thoát phiên game ghi log gồm **Avg FPS**, **`1% Low FPS`**, độ ổn định (`%`), nhiệt đỉnh và % hao pin.
    - **Quick Settings Tiles (3 ô trên thanh thông báo)**: Bật/tắt nhanh **Game Space**, **HUD Monitor**, và **Boost ⚡**.
    - **Safe Recovery**: `BootRecoveryReceiver` & `GameSpaceRestoreManager` tự khôi phục trạng thái gốc khi thoát game, tắt Game Space hoặc khởi động lại sau sự cố.
    - **3 tầng quyền rõ ràng đồng bộ giữa Game Hub & Game Space**:
      - **Chuẩn (Không cần Shizuku/Root)**: Chỉnh & Khóa độ sáng (`WRITE_SETTINGS`), Khóa xoay màn hình, Chống làm phiền (DND), Tập trung 1 chạm, Đo Touch Sampling Rate (Hz), Đo Ping 10 gói & Packet Loss %, Test tốc độ đọc I/O (MB/s), Giữ sáng màn hình, Tâm ngắm ảo & Floating HUD.
      - **Shizuku**: `Boost ⚡`, Kịch bản Mát máy, Fixed Performance Mode, Wi-Fi Low-Latency, Tắt Window Blur, Tạm dừng Auto-Sync, Chạm & Chống vuốt cạnh, Private DNS (`1.1.1.1` / `Google` / `AdGuard`), Tần số quét (`60/90/120/Auto`), Render Downscale (`100%–60%`), Driver ANGLE, Compile AOT và Dọn RAM/Cache.
      - **Root 🔒 (`su uid=0`, khóa cứng nếu chưa Root)**: `Ultra Boost 🔥`, CPU Governor (`performance`/`schedutil`), Trần xung CPU, GPU Max Boost, Dọn PageCache, I/O Scheduler, TCP Congestion (`BBR`), Sạc Bypass.
    - **Hồ sơ riêng từng game & Xuất thẻ kết quả**: Lưu cấu hình FPS/Render/Auto-HUD/Auto-Log theo từng package và xuất ảnh thẻ phiên chơi game.
11. **Hệ thống & ROM**: Nhận diện **ROM Stock** / **ROM Mod** (`hypervs`, `hyperur`, `projectryuu`, `xiaomi.eu`, `vsteam`...) kèm `(Base: <mã gốc>)`, kiểm tra Bootloader xuyên sâu (`cmdline`, `vbmeta`, `veritymode`, **Hardware Key Attestation TEE** chống spoof Keybox), **Baseband**, **Kernel**, **Phiên bản phần cứng**, **Ngày kích hoạt thiết bị**, **Serial Fastboot**, cùng mục **IMEI 1 / IMEI 2 / S/N** mặc định ẩn (có nút Hiện & Copy).
12. **Cài đặt 1.0, Theme Studio, Backup JSON & Snapshots**: Tùy biến **4 màu Accent**, nền **AMOLED `#000000`**, giảm chuyển động, ngôn ngữ **Tiếng Việt / English**, chỉnh **độ mờ nền Widget Glance (`35%–100%`)**, **Sao lưu & Khôi phục JSON toàn bộ cấu hình**, **So sánh Bản chụp Hiệu năng trước/sau (ROM & Kernel)**, bản quyền, miễn trừ trách nhiệm, QR Donate MoMo và **GitHub OTA Updater**.

### Điểm mới `v1.3.4.2` — Chuẩn hóa UI, Tối ưu Drawer & Tăng cường Bảo mật
- **Sửa đúng tên 2 tab Navigation Drawer**: Đổi **Kiểm tra & Benchmark** (Tab 9) và **Game Hub & Không gian** (Tab 10); làm gọn tiêu đề TopBar `Cài đặt` (bỏ hậu tố `v1.3`).
- **Tối ưu hoá giao diện**: Chia 12 tab Drawer thành 4 nhóm có tiêu đề rõ ràng, mục đang chọn có viền mảnh tinh tế, đường phân cách TopBar mờ và hiệu ứng chuyển màu mượt cho `FloatingPillBottomBar`.
- **Tăng cường & cập nhật Chính sách Bảo mật**: Bắt buộc **HTTPS-only** (`network_security_config` + `usesCleartextTraffic="false"`), tắt `allowBackup="false"`, whitelist tên miền GitHub & **đối chiếu SHA-256 chữ ký số APK** khi OTA, chống SSRF/OOM ảnh nền Game Hub (8 MB), giới hạn sao lưu JSON (2 MB), và bổ sung thẻ **Chính sách Bảo mật** trực tiếp trong tab Cài đặt & Bản quyền.

### Điểm mới Wave 3 (`v1.3.2` — Hệ thống Pro, Phân tích Sâu & Đồng bộ)
- **#9 Truy vết Wakelock & App ăn CPU ngầm** (`[Shizuku]`): Quét `dumpsys batterystats` & `top`, dừng nhanh app ăn pin bằng `am force-stop`.
- **#19 Phân tích Frametime & Xuất CSV** (`[Chuẩn]`): **0.1% Low FPS**, `%` Stutter (`>25ms`), biểu đồ Frametime (ms), lọc theo từng game và xuất `.csv`.
- **#20 Cache / Shader & Trạng thái ART từng Game** (`[Shizuku]`): Đọc trạng thái `dexopt` (`speed-profile`/`everything`) và dọn cache riêng cho từng game.
- **#21 Quản lý Ứng dụng Pro & Debloater an toàn** (`[Shizuku]`): Phân loại **ABI (`64-bit`/`32-bit`)**, **Đóng băng/Mở lại**, **Gỡ an toàn User 0 (`-k`)** kèm **Thùng rác khôi phục 1 chạm**.
- **#22 Bảo mật sâu, StrongBox & Watchdog**: Điểm bảo mật 0–100 (StrongBox, Hardware Keystore, Widevine/HDCP, AVB, SELinux) + Accessibility & Overlay Watchdog.
- **#23 Trình xem Logcat & dmesg trực tiếp** (`[Shizuku / Root 🔒]`): Lọc mức độ `E/W/I/D/V`, từ khóa/package, `dmesg` khóa Root và xuất `.log`.
- **#24 Sao lưu & Khôi phục JSON** + **#25 So sánh Bản chụp Hiệu năng (ROM & Kernel)**.

---

## 10 Widget màn hình chính (Jetpack Glance)

Tất cả Widget đều hỗ trợ độ mờ nền tùy biến (`Widget Studio`), nền AMOLED, ảnh xem trước mẫu (`previewLayout`) và nút làm mới `↻`:
- `Thông tin thiết bị` • `Pin & Dòng điện` • `CPU & Xung nhịp` • `RAM & Lưu trữ` • `Mạng & Kết nối`
- `Tổng quan thiết bị` • `Kiểu terminal (4x2)` • `RAM sử dụng (2x1)` • `Bento (4x2)` • `Game Booster (4x2)`

---

## Build & Ký Keystore trên GitHub Actions

- **APK Release & Unit Tests** ([.github/workflows/android.yml](.github/workflows/android.yml)): Tự động chạy `gradle testDebugUnitTest assembleRelease`, ký APK bằng keystore từ Secrets và tạo GitHub Release khi có tag `v*`.
- **GitHub Pages Web** ([.github/workflows/pages.yml](.github/workflows/pages.yml)): Tự động triển khai thư mục `docs/` lên [https://ngocnam2006.github.io/infodev](https://ngocnam2006.github.io/infodev) khi có thay đổi trong `docs/**`.

### Cấu hình GitHub Repository Secrets
Thêm 4 secrets trong **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Nội dung file `.jks` mã hóa Base64
- `KEYSTORE_PASSWORD`: Mật khẩu keystore
- `KEY_ALIAS`: Alias của key
- `KEY_PASSWORD`: Mật khẩu của key

---

## Bảo mật, Bản quyền & Miễn trừ trách nhiệm pháp lý

*Áp dụng thống nhất cho cả **Ứng dụng (`com.infodev`)**, **Mã nguồn Repository** và **Trang web (`ngocnam2006.github.io/infodev`)**:*

- **Giấy phép (License)**: Phát hành theo **MIT License** — xem [LICENSE](LICENSE) (© 2026–2027 **Hồ Ngọc Nam / NgocNam2006**).
- **Bản quyền & Miễn trừ trách nhiệm pháp lý**: Xem chi tiết tại [DISCLAIMER.md](DISCLAIMER.md).
- **Chính sách Bảo mật**: Xem chi tiết tại [SECURITY.md](SECURITY.md).
