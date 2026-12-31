# Thông tin thiết bị (InfoDev)

Ứng dụng Android Native (Kotlin + Jetpack Compose + Jetpack Glance) hiển thị toàn diện thông tin phần cứng, hệ thống, pin, mạng, máy ảnh, cảm biến và hỗ trợ **6 Widget màn hình chính**.

## Tính năng chính
- **7 Tab thông tin**:
  1. **Bảng điều khiển**: Tải CPU & biểu đồ real-time, xung nhịp từng nhân, Pin, Mạng, Ứng dụng, Màn hình, RAM, Lưu trữ, 6 phím tắt nhanh, Thông tin thiết bị & Uptime.
  2. **Phần cứng**: CPU (cụm nhân, governor, ABI), GPU (OpenGL/Vulkan), Màn hình (độ phân giải, Hz, ppi, HDR), RAM & ZRAM, Lưu trữ, Bluetooth 4/5, Âm thanh & Video Codecs, USB/NFC/UWB/Sinh trắc học.
  3. **Hệ thống**: Thiết bị, Hệ điều hành, Cập nhật (Treble, Dynamic Partitions, A/B Slot), Bảo mật, Môi trường chạy, Widevine DRM.
  4. **Pin**: %, trạng thái sạc/xả, nhiệt độ, điện áp, công suất (W), biểu đồ dòng điện (mA), dung lượng thiết kế & chu kỳ sạc.
  5. **Mạng**: Wi-Fi (SSID, BSSID, tần số, kênh, chuẩn, DHCP, IPv4/IPv6, hỗ trợ 5GHz/6GHz) & Di động / Dual SIM.
  6. **Máy ảnh**: Camera2 API (MP, khẩu độ, tiêu cự 35mm, OIS, kích cỡ cảm biến/pixel, ISO, màn trập, hồ sơ quay video).
  7. **Cảm biến**: Toàn bộ cảm biến trên thiết bị (nhà sản xuất, loại, độ phân giải, phạm vi, dòng tiêu thụ mA, wake-up).
- **6 Widget màn hình chính (Jetpack Glance)**:
  1. `Thông tin thiết bị` (tên máy, SoC, Android, uptime)
  2. `Pin & Dòng điện` (%, nhiệt độ, mA, V/W)
  3. `CPU & Xung nhịp` (tải %, số nhân, xung trung bình, governor)
  4. `RAM & Lưu trữ` (dung lượng đã dùng/tổng, %)
  5. `Mạng & Kết nối` (Wi-Fi/Di động, tốc độ, tín hiệu, IPv4)
  6. `Tổng quan thiết bị` (Pin + RAM + Lưu trữ + Mạng)

## Build trên GitHub Actions
Workflow `.github/workflows/android.yml` tự động build Debug APK bằng JDK 17 + Gradle 8.10.2 và xuất artifact `ThongTinThietBi-debug-apk`.
