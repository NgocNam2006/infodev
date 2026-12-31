# Chính sách Bảo mật (Security Policy) — InfoDev

## 1. Phiên bản được hỗ trợ

| Phiên bản | Trạng thái hỗ trợ |
| :--- | :--- |
| `v0.3.x` | Đang hỗ trợ & cập nhật bảo mật |
| `< v0.3.0` | Ngừng hỗ trợ (khuyến nghị cập nhật lên bản mới nhất) |

---

## 2. Kiến trúc Bảo mật & Quyền riêng tư

- **Không thu thập dữ liệu người dùng (Zero Telemetry)**: **InfoDev** hoạt động hoàn toàn cục bộ trên thiết bị. Ứng dụng không thu thập, lưu trữ đám mây hay gửi bất kỳ dữ liệu cá nhân, số serial, hoặc thông tin định danh thiết bị ra bên ngoài.
- **Kết nối mạng tối giản**: Ứng dụng chỉ gọi `https://api.github.com/repos/NgocNam2006/infodev/releases` qua HTTPS khi kiểm tra cập nhật OTA và tải file `.apk` chính thức từ GitHub Releases.
- **Ký số APK (Keystore Signing)**: Mọi bản phát hành chính thức trên GitHub Releases đều được biên dịch tự động trên **GitHub Actions** và ký bằng keystore bảo vệ qua **GitHub Repository Secrets** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), không lưu thông tin nhạy cảm trong mã nguồn.

### Giải thích quyền hệ thống (Permissions)
| Quyền | Mục đích sử dụng |
| :--- | :--- |
| `ACCESS_WIFI_STATE` / `ACCESS_FINE_LOCATION` | Đọc tên Wi-Fi (SSID), BSSID và cường độ tín hiệu mạng |
| `READ_PHONE_STATE` | Đọc thông tin nhà mạng và trạng thái Dual SIM |
| `CAMERA` | Đọc thông số Camera2 API và bật/tắt đèn flash khi test phần cứng |
| `SYSTEM_ALERT_WINDOW` | Hiển thị cửa sổ nổi (Floating Monitor) khi người dùng tự bật |
| `REQUEST_INSTALL_PACKAGES` | Mở trình cài đặt APK hệ thống khi người dùng chủ động cập nhật OTA |
| `QUERY_ALL_PACKAGES` | Liệt kê danh sách ứng dụng đã cài trong tab **Ứng dụng** |

---

## 3. Báo cáo lỗ hổng bảo mật

Nếu phát hiện lỗi bảo mật hoặc vấn đề liên quan đến quyền riêng tư trong **InfoDev**, vui lòng báo cáo qua:
- **GitHub Security Advisories** hoặc **GitHub Issues**: https://github.com/NgocNam2006/infodev/issues

Vui lòng mô tả chi tiết phiên bản app, thiết bị/ROM đang dùng và các bước tái hiện để tác giả xử lý kịp thời.
