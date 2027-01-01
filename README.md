# InfoDev — Thông tin thiết bị (`v0.4.4.2`)

**InfoDev** (`com.infodev`) là ứng dụng Android Native viết bằng **Kotlin**, **Jetpack Compose (Material 3)** và **Jetpack Glance**, mang giao diện **Dark Bento Telemetry** hiện đại để theo dõi toàn diện phần cứng, hệ thống, ROM, cảm biến, nhiệt độ, pin, mạng, máy ảnh, ứng dụng, kiểm tra phần cứng và hỗ trợ **9 Widget màn hình chính dạng module**.

---

## Tính năng nổi bật

- **Điều hướng Menu 3 gạch (`☰`) gọn gàng (11 mục)**:
  1. **Tổng quan**: Tên máy thương mại, ô **Mã máy** & **Serial Fastboot** (qua Shizuku/Root, chạm để sao chép), ROM & Base, RAM, Lưu trữ, CPU Telemetry, Pin, Mạng, Màn hình, Ứng dụng.
  2. **Phần cứng**: Ô riêng **Tên CPU** & **Mã CPU**, cụm nhân CPU, **GPU** từ `GL_RENDERER` (Vulkan/OpenGL ES), Màn hình (Hz, ppi, HDR), RAM/ZRAM, Bluetooth 4/5, Audio/Video Codecs, NFC/UWB/USB/Sinh trắc học.
  3. **Giám sát hệ thống (`0.75s/lần`)**: Biểu đồ nhật ký thời gian thực theo 6 khung thời gian **`1m, 2m, 5m, 10m, 15m, 30m`** cho CPU (Theo cụm/Theo lõi), GPU, Bộ nhớ, Pin, Mạng và Nhiệt độ.
  4. **Pin & Năng lượng**: %, nhiệt độ, dòng điện (mA), điện áp (V), công suất (W), dung lượng thiết kế, chu kỳ sạc.
  5. **Mạng & SIM**: Wi-Fi (SSID, BSSID, tần số, kênh, chuẩn, DHCP, IPv4/IPv6) và Di động / Dual SIM.
  6. **Cảm biến & Nhiệt độ**: Toàn bộ cảm biến HAL + dữ liệu trực tiếp (`X/Y/Z`, `lux`, `°C`...) và **Thermal Zones** (`/sys/class/thermal/thermal_zone*`).
  7. **Máy ảnh**: Camera2 API + nhận diện **Quad-Bayer 4-in-1** (`50 MP`, `20 MP`...) tách rõ **Cảm biến gốc (Max Res)** và **Megapixel hiệu dụng**.
  8. **Game Hub & Không gian trò chơi (Game Space)**: Tối ưu phân 3 tầng quyền rõ ràng (**Chuẩn** không cần Shizuku/Root: Độ sáng, Khóa sáng, Khóa xoay, DND, Tập trung 1 chạm, Ping 10 gói & Loss, Test I/O, Đo Touch Sampling Rate Hz; **Shizuku**: Boost ⚡, Mát máy, Fixed Perf, Wi-Fi Low-Latency, Tắt Blur, Render Downscale, Refresh Rate, ANGLE Driver, AOT; **Root 🔒**: Ultra Boost 🔥, CPU Governor, Trần xung, GPU Max Boost, I/O Scheduler, TCP BBR, Sạc Bypass), Hồ sơ từng game riêng và Tâm ngắm ảo / Floating HUD.
  9. **Ứng dụng**: Danh sách ứng dụng đã cài, tìm kiếm theo tên/package, phân loại `GAME`, dung lượng APK và nút gạt **Hiện/Ẩn ứng dụng hệ thống**.
  9. **Kiểm tra & Cửa sổ nổi**: Test điểm chết màn hình, đa chạm (Multi-touch), rung, đèn pin, loa (880Hz), tiệm cận và **Cửa sổ nổi (Floating Monitor)** hiển thị `CPU % • °C • RAM % • mA`.
  10. **Hệ thống & ROM**: Nhận diện **ROM Stock** / **ROM Mod** (`hypervs`, `hyperur`, `projectryuu`, `xiaomi.eu`, `vsteam`...) kèm `(Base: <mã gốc>)`, kiểm tra Bootloader xuyên sâu (`cmdline`, `vbmeta`, `veritymode`, **Hardware Key Attestation TEE**) và **Serial Fastboot**.
  11. **Copyright & Donate**: Thông tin bản quyền, QR Donate MoMo (VietQR / Napas 247) và **GitHub OTA Updater** (đọc Markdown Changelog, tải APK và cài đặt trực tiếp).
- **9 Widget màn hình chính có ảnh mẫu sẵn (`previewLayout`) & nút Refresh `↻`**:
  - `Thông tin thiết bị`, `Pin & Dòng điện`, `CPU & Xung nhịp`, `RAM & Lưu trữ`, `Mạng & Kết nối`, `Tổng quan thiết bị`, `Kiểu terminal (4x2)`, `RAM sử dụng (2x1)` và `Tổng quan về thiết bị Bento (4x2)`.
- **Xuất & Chia sẻ Báo cáo thiết bị**: Nút chia sẻ nhanh toàn bộ thông số máy dạng Markdown ngay trên thanh tiêu đề.

---

## Build & Ký Keystore trên GitHub Actions

Workflow [.github/workflows/android.yml](.github/workflows/android.yml) tự động build Release APK (`assembleRelease`) và xuất bản GitHub Release khi có tag `v*`.

### Cấu hình GitHub Repository Secrets
Thêm 4 secrets trong **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Nội dung file `.jks` mã hóa Base64
- `KEYSTORE_PASSWORD`: Mật khẩu keystore
- `KEY_ALIAS`: Alias của key
- `KEY_PASSWORD`: Mật khẩu của key

---

## Bảo mật, Bản quyền & Miễn trừ trách nhiệm pháp lý

- **Chính sách Bảo mật**: Xem chi tiết tại [SECURITY.md](SECURITY.md).
- **Bản quyền & Miễn trừ trách nhiệm pháp lý**: Xem chi tiết tại [DISCLAIMER.md](DISCLAIMER.md) và [LICENSE](LICENSE) (MIT License — © 2026 **Hồ Ngọc Nam / NgocNam2006**).
