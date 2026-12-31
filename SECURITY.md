# Chính sách Bảo mật (Security Policy) — InfoDev

## 1. Phiên bản được hỗ trợ

| Phiên bản | Trạng thái hỗ trợ |
| :--- | :--- |
| `v0.3.x` | Đang hỗ trợ & cập nhật bảo mật |
| `< v0.3.0` | Ngừng hỗ trợ (khuyến nghị cập nhật qua OTA lên bản mới nhất) |

---

## 2. Kiến trúc Bảo mật & Quyền riêng tư

- **Hoạt động cục bộ (Zero Telemetry)**: **InfoDev** không thu thập, không lưu trữ đám mây và không gửi bất kỳ dữ liệu cá nhân, số serial, hoặc thông tin định danh thiết bị nào ra máy chủ bên ngoài.
- **Kết nối mạng tối giản**: Ứng dụng chỉ kết nối HTTPS tới `https://api.github.com/repos/NgocNam2006/infodev/releases` khi kiểm tra cập nhật OTA và tải file `.apk` chính thức từ GitHub Releases.
- **Ký số APK (Keystore Signing)**: Mọi bản phát hành chính thức được build tự động trên **GitHub Actions** và ký bằng keystore bảo vệ qua **GitHub Repository Secrets** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), không chứa mật khẩu hay khóa bí mật trong mã nguồn.
- **Phạm vi Shizuku / Root (`su`) & Key Attestation**:
  - Quyền Shizuku hoặc Root (`su`) chỉ được sử dụng ở chế độ **chỉ đọc (read-only)** để truy vấn thuộc tính `ro.boot.serialno` / `ro.serialno` khi người dùng chủ động cấp quyền; ứng dụng **không** sửa đổi, ghi đè hay can thiệp tệp tin hệ thống.
  - Khóa kiểm tra **Hardware Key Attestation** (`infodev_attest_probe`) trong AndroidKeyStore được tạo tạm thời để đọc chứng chỉ TEE/StrongBox và tự động xóa ngay sau khi hoàn tất.

### Bảng giải thích quyền hệ thống (Permissions)
| Quyền | Mục đích sử dụng |
| :--- | :--- |
| `ACCESS_WIFI_STATE` / `ACCESS_FINE_LOCATION` | Đọc tên Wi-Fi (SSID), BSSID và cường độ tín hiệu |
| `READ_PHONE_STATE` | Đọc thông tin nhà mạng và trạng thái Dual SIM |
| `CAMERA` | Đọc thông số Camera2 API và bật/tắt đèn flash khi kiểm tra phần cứng |
| `SYSTEM_ALERT_WINDOW` | Hiển thị cửa sổ nổi (Floating Monitor) khi người dùng tự bật |
| `VIBRATE` | Kiểm tra mô-tơ rung trong mục Kiểm tra phần cứng |
| `REQUEST_INSTALL_PACKAGES` | Mở trình cài đặt APK hệ thống khi người dùng chủ động cập nhật OTA |
| `QUERY_ALL_PACKAGES` | Liệt kê danh sách ứng dụng đã cài trong tab **Ứng dụng** |
| `moe.shizuku.manager.permission.API_V23` | Đọc `Serial fastboot` qua Shizuku khi người dùng cấp quyền |

---

## 3. Báo cáo lỗ hổng bảo mật

Nếu phát hiện lỗ hổng bảo mật hoặc vấn đề quyền riêng tư trong **InfoDev**, vui lòng báo cáo qua:
- **GitHub Issues / Security Advisories**: https://github.com/NgocNam2006/infodev/issues

Vui lòng cung cấp phiên bản InfoDev, thiết bị/ROM đang sử dụng và các bước tái hiện để tác giả khắc phục kịp thời.
