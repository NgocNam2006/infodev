# Chính sách Bảo mật (Security Policy) — InfoDev

## 1. Phiên bản được hỗ trợ

| Phiên bản | Trạng thái hỗ trợ |
| :--- | :--- |
| `v1.0.x` | Phiên bản chính thức — Hỗ trợ & cập nhật đầy đủ |
| `v0.4.x` | Nhánh thử nghiệm trước v1.0 (khuyến nghị cập nhật OTA lên `v1.0.0`) |
| `< v0.3.0` | Ngừng hỗ trợ |

---

## 2. Kiến trúc Bảo mật & Quyền riêng tư (App & Website)

- **Hoạt động cục bộ (Zero Telemetry)**: Cả ứng dụng **InfoDev** lẫn website tĩnh `ngocnam2006.github.io/infodev` đều **không** thu thập dữ liệu cá nhân, không gắn tracker, không lưu cookie quảng cáo và không gửi số IMEI, S/N hay nhật ký thiết bị lên máy chủ bên ngoài.
- **Bảo vệ thông tin định danh nhạy cảm**: Trong ứng dụng, `IMEI 1`, `IMEI 2` và `S/N` được **che mặc định** (`••••`) và chỉ hiển thị cục bộ trên màn hình khi người dùng tự nhấn nút **Hiện**.
- **Kết nối mạng tối giản**: App chỉ gọi HTTPS tới `https://api.github.com/repos/NgocNam2006/infodev/releases` khi kiểm tra OTA và tải APK chính thức từ GitHub Releases. Công cụ **Đo Ping & Jitter** chỉ mở kết nối TCP tới DNS công cộng (`1.1.1.1`, `8.8.8.8`, `94.140.14.14`) theo thao tác bấm của người dùng.
- **Ký số APK (Keystore Signing)**: Mọi bản phát hành được build tự động trên **GitHub Actions** và ký bằng keystore bảo vệ trong **GitHub Repository Secrets** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), không lưu khóa bí mật trong mã nguồn.
- **Phạm vi Shizuku / Root (`su`) & Key Attestation**:
  - Tính năng đọc thông số hệ thống (`Serial fastboot`, `SurfaceFlinger FPS`, `/proc/stat`, `/proc/cmdline`, `Bootloader`) hoạt động chỉ đọc.
  - Các tinh chỉnh tối ưu qua **Shizuku** hoặc **Root** chỉ thực thi khi người dùng tự thao tác bật; toàn bộ mục **Kernel & Bypass** và **Ultra Boost** bị **khóa cứng** nếu thiết bị chưa có Root thực sự (`su uid=0`).
  - Khóa kiểm tra **Hardware Key Attestation** (`infodev_attest_probe`) trong AndroidKeyStore được tạo tạm thời để đọc chứng chỉ TEE/StrongBox và xóa ngay sau khi hoàn tất.

### Bảng giải thích quyền hệ thống (Permissions)

| Quyền | Mục đích sử dụng |
| :--- | :--- |
| `ACCESS_WIFI_STATE` / `ACCESS_FINE_LOCATION` | Đọc SSID, BSSID, tần số và cường độ Wi-Fi |
| `READ_PHONE_STATE` | Đọc thông tin nhà mạng, Dual SIM và định danh thiết bị cục bộ (nếu OEM cho phép) |
| `BLUETOOTH_CONNECT` | Đọc trạng thái Bluetooth 4/5 và thiết bị âm thanh kết nối |
| `CAMERA` | Đọc thông số Camera2 API và bật/tắt đèn flash khi test phần cứng |
| `SYSTEM_ALERT_WINDOW` | Hiển thị **Cửa sổ nổi HUD** và **Không gian trò chơi (Game Space)** |
| `PACKAGE_USAGE_STATS` | Nhận diện game đang chạy ở tiền cảnh cho Auto Game Space |
| `ACCESS_NOTIFICATION_POLICY` | Bật/tắt chế độ **Không làm phiền (DND)** ở mức Chuẩn |
| `WRITE_SETTINGS` | Chỉnh độ sáng, khóa sáng thủ công và khóa xoay màn hình ở mức Chuẩn |
| `VIBRATE` | Kiểm tra mô-tơ rung trong mục Kiểm tra phần cứng |
| `REQUEST_INSTALL_PACKAGES` | Mở trình cài đặt APK hệ thống khi người dùng chủ động cập nhật OTA |
| `QUERY_ALL_PACKAGES` | Liệt kê ứng dụng & tự nhận diện game (`CATEGORY_GAME`) |
| `RECEIVE_BOOT_COMPLETED` | Chạy `BootRecoveryReceiver` để tự động khôi phục trạng thái gốc nếu máy tắt đột ngột khi đang Boost |
| `moe.shizuku.manager.permission.API_V23` | Đọc FPS/Stat/Serial Fastboot và tối ưu game qua Shizuku khi người dùng cấp quyền |

---

## 3. Báo cáo lỗ hổng bảo mật

Nếu phát hiện lỗ hổng bảo mật hoặc vấn đề quyền riêng tư trong ứng dụng hoặc website **InfoDev**, vui lòng báo cáo qua:
- **GitHub Issues / Security Advisories**: https://github.com/NgocNam2006/infodev/issues

Vui lòng đính kèm phiên bản InfoDev, dòng máy/ROM và các bước tái hiện để tác giả xử lý kịp thời.
