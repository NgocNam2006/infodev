# InfoDev — Thông tin thiết bị (`v0.3.2`)

**InfoDev** (`com.infodev`) là ứng dụng Android Native viết bằng **Kotlin**, **Jetpack Compose (Material 3)** và **Jetpack Glance**, mang phong cách giao diện **Dark Bento Telemetry** hiện đại để theo dõi toàn diện phần cứng, hệ thống, ROM, cảm biến, nhiệt độ, pin, mạng, máy ảnh và hỗ trợ **6 Widget màn hình chính dạng module**.

---

## Tính năng nổi bật

- **Giao diện Dark Bento Telemetry**:
  - Bố cục **Bottom Navigation Bar 5 mục** kết hợp **Segmented Pill Bar** chuyển nhanh các phân mục.
  - Đồng hồ đo cung tròn (`TelemetryGauge`), biểu đồ sóng neon (`NeonWaveformChart`) và thanh tiến trình mượt mà.
- **Kiểm tra ROM & Bootloader chuyên sâu**:
  - Phân biệt **ROM Stock** (HyperOS, MIUI, One UI, ColorOS/OxygenOS, Stock Android) và **ROM Mod** (hypervs, hyperur, projectryuu, xiaomi.eu, vsteam, custom ROM...) kèm ghi chú `(Base: <mã gốc>)` khi mã phiên bản khác chuẩn hãng.
  - Kiểm tra chéo Bootloader từ `/proc/cmdline`, `ro.boot.flash.locked`, `ro.boot.verifiedbootstate`, `ro.boot.vbmeta.device_state`, `ro.boot.veritymode` và đối chiếu trạng thái ROM Mod / Root để phát hiện nghi vấn giả mạo Keybox.
- **Đầy đủ thông số Phần cứng, Pin, Mạng, Máy ảnh & Cảm biến**:
  - **Tổng quan**: Tải CPU & xung nhịp từng nhân, RAM, Lưu trữ, Pin, Mạng, Màn hình, Ứng dụng.
  - **Phần cứng**: Cụm nhân CPU, GPU (OpenGL/Vulkan), Màn hình (Hz, ppi, HDR), RAM/ZRAM, Bluetooth 4/5, Audio/Video Codecs, NFC/UWB/USB/Sinh trắc học.
  - **Pin & Mạng**: % pin, nhiệt độ, dòng điện (mA), điện áp (V), công suất (W), Wi-Fi + DHCP + IPv4/IPv6 + Di động / Dual SIM.
  - **Cảm biến & Máy ảnh**: Đọc toàn bộ cảm biến HAL + dữ liệu trực tiếp (`X/Y/Z`, `lux`, `°C`...), **Thermal Zones** (`/sys/class/thermal/thermal_zone*`), và thông số Camera2 API.
- **6 Widget màn hình chính dạng Module (Jetpack Glance)**:
  1. `Thông tin thiết bị`
  2. `Pin & Năng lượng`
  3. `CPU Telemetry`
  4. `RAM & Lưu trữ`
  5. `Mạng & Kết nối`
  6. `Tổng quan thiết bị`
- **Copyright & Donate**: Tích hợp thông tin bản quyền và QR Donate MoMo (VietQR / Napas 247) hỗ trợ lưu ảnh về máy.

---

## Build & Ký Keystore trên GitHub Actions

Workflow [.github/workflows/android.yml](.github/workflows/android.yml) tự động build bản Release APK (`assembleRelease`) và xuất bản GitHub Release khi có tag `v*`.

### Cấu hình GitHub Repository Secrets
Để ký APK bằng keystore cố định của bạn (không lưu mật khẩu trong mã nguồn), hãy thêm 4 secrets sau trong **Settings → Secrets and variables → Actions**:

| Secret | Mô tả |
| :--- | :--- |
| `KEYSTORE_BASE64` | Nội dung file `.jks` đã mã hóa Base64 (`base64 -w0 infodev-release.jks`) |
| `KEYSTORE_PASSWORD` | Mật khẩu keystore |
| `KEY_ALIAS` | Alias của key trong keystore |
| `KEY_PASSWORD` | Mật khẩu của key |

*(Nếu chưa cấu hình `KEYSTORE_BASE64`, CI sẽ tự tạo keystore tạm thời bằng mật khẩu ngẫu nhiên `openssl rand` trong lúc build).*

---

## Bảo mật, Bản quyền & Miễn trừ trách nhiệm

- **Bảo mật (Security Policy)**: Xem chi tiết tại [SECURITY.md](SECURITY.md). InfoDev không thu thập dữ liệu cá nhân, chỉ kết nối HTTPS tới GitHub Releases khi kiểm tra/tải bản cập nhật OTA.
- **Bản quyền (License)**: Phát hành theo giấy phép **MIT License** — xem chi tiết tại [LICENSE](LICENSE). © 2026 **Hồ Ngọc Nam (NgocNam2006)**. Các nhãn hiệu bên thứ ba (Android, Qualcomm Snapdragon, MediaTek Dimensity, Xiaomi, HyperOS, MoMo, VietQR...) thuộc quyền sở hữu của các đơn vị tương ứng.
- **Miễn trừ trách nhiệm (Disclaimer)**: Mọi thông số phần cứng, cảm biến, nhiệt độ, trạng thái ROM (`ROM Stock` / `ROM Mod`) và Bootloader được thu thập từ API hệ thống Android và thuộc tính phần mềm của thiết bị; độ chính xác có thể phụ thuộc vào firmware/HAL của từng nhà sản xuất (OEM) hoặc ROM tùy chỉnh. Ứng dụng chỉ phục vụ mục đích tra cứu, theo dõi và kiểm tra phần cứng không can thiệp ghi hệ thống; tác giả không chịu trách nhiệm đối với các rủi ro phát sinh từ việc người dùng tự ý root, mở khóa bootloader hoặc cài đặt ROM bên thứ ba.
