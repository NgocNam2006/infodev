# Chính sách Bảo mật (Security Policy) — InfoDev

*Cập nhật lần cuối: `v1.3.4.2` — Áp dụng thống nhất cho **Ứng dụng Android InfoDev (`com.infodev`)**, **Mã nguồn GitHub (`NgocNam2006/infodev`)** và **Trang web giới thiệu chính thức (`https://ngocnam2006.github.io/infodev`)**.*

## 1. Phiên bản được hỗ trợ

| Phiên bản | Trạng thái hỗ trợ |
| :--- | :--- |
| `v1.3.x` | Đang hỗ trợ đầy đủ & khuyến nghị (bản mới nhất: `v1.3.4.4`) |
| `v1.0.x – v1.2.x` | Hỗ trợ giới hạn — Khuyến nghị cập nhật OTA lên `v1.3.4.4` |
| `< v1.0.0` | Ngừng hỗ trợ |

---

## 2. Kiến trúc Bảo mật & Quyền riêng tư (App & Website)

- **Hoạt động cục bộ (Zero Telemetry)**: Cả ứng dụng **InfoDev** lẫn website tĩnh `ngocnam2006.github.io/infodev` đều **không** thu thập dữ liệu cá nhân, không gắn tracker, không lưu cookie quảng cáo và không gửi số `IMEI`, `S/N`, tọa độ chạm hay nhật ký thiết bị lên máy chủ bên ngoài.
- **Bảo vệ thông tin định danh nhạy cảm**: Trong ứng dụng, `IMEI 1`, `IMEI 2` và `S/N` được **che mặc định** (`••••`) và chỉ hiển thị cục bộ trên màn hình khi người dùng tự nhấn nút **Hiện**.
- **Kết nối mạng tối giản**: App chỉ gọi HTTPS tới `https://api.github.com/repos/NgocNam2006/infodev/releases` khi kiểm tra OTA và tải APK chính thức từ GitHub Releases. Công cụ **Đo Ping & Jitter** chỉ mở kết nối TCP tới DNS công cộng (`1.1.1.1`, `8.8.8.8`, `94.140.14.14`) theo thao tác bấm của người dùng.
- **Ký số APK (Keystore Signing)**: Mọi bản phát hành được build tự động trên **GitHub Actions** và ký bằng keystore bảo vệ trong **GitHub Repository Secrets** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), không lưu khóa bí mật trong mã nguồn.

### Các lớp tăng cường bảo mật mới (`v1.3.4.2`)

1. **Bắt buộc HTTPS toàn ứng dụng (`network_security_config`)**:
   - Đặt `cleartextTrafficPermitted="false"` trong `res/xml/network_security_config.xml` và `android:usesCleartextTraffic="false"` trong `AndroidManifest.xml`, chỉ tin cậy chứng chỉ CA hệ thống. Mọi kết nối HTTP không mã hóa đều bị chặn ở tầng hệ điều hành.
2. **Chặn sao lưu trích xuất tự động (`android:allowBackup="false"`)**:
   - Ngăn chặn trích xuất cục bộ dữ liệu ứng dụng (cấu hình game, danh sách Debloater Trash, nhật ký pin/hiệu năng) qua `adb backup` hoặc sao lưu đám mây tự động. Người dùng vẫn có thể chủ động sao lưu / khôi phục có kiểm soát qua file JSON (**SAF Backup #24**).
3. **Xác thực chuỗi cập nhật OTA (`OtaUpdater`)**:
   - **Whitelist tên miền GitHub chính thức**: Chỉ chấp nhận HTTPS từ `github.com`, `api.github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com` và kiểm tra lại ở **từng bước chuyển hướng (tối đa 4 redirect)**, chặn URL chứa thông tin xác thực (`user:pass@`).
   - **Chống Path Traversal & Giới hạn dung lượng**: Làm sạch tên tệp `.apk` trước khi lưu vào thư mục `cache/ota/`, xác minh `canonicalPath` và giới hạn kích thước tải xuống tối đa **150 MB**.
   - **Đối chiếu gói & mã băm `.apk.sha256` trước khi cài đặt**: Tự động tải tệp `.sha256` kèm theo bản phát hành trên GitHub Releases (nếu có), kiểm tra khớp đúng mã **SHA-256** của tệp APK tải về và xác minh `packageName == "com.infodev"`. Nếu sai lệch SHA-256 hoặc hỏng gói, tệp bị xóa ngay lập tức và chặn cài đặt. *(Bảo vệ chữ ký số liên tục giữa các bản cập nhật do Android PackageInstaller đảm nhiệm khi đã cấu hình keystore cố định `KEYSTORE_BASE64`.)*
4. **Chống SSRF & OOM khi tải ảnh nền Game Hub (`GameArtCache`)**:
   - Chỉ chấp nhận liên kết **HTTPS công khai**; chặn toàn bộ `http://`, `localhost`, `*.local`, `*.localhost`, `*.internal`, IP nội bộ/loopback/link-local (`127.*`, `10.*`, `192.168.*`, `172.16.*–172.31.*`, `169.254.*`, `0.*`, IPv6 `::1`, `::`, `fe80:*`, `fc*`, `fd*`) và IPv4 dạng số nguyên không dấu chấm ở mọi bước chuyển hướng (tối đa 3 hop).
   - Giới hạn dung lượng đọc ảnh tối đa **8 MB** để tránh tràn bộ nhớ (OOM).
5. **Kiểm soát nhập sao lưu JSON (`BackupAndSnapshotManager`)**:
   - Kiểm tra cấu trúc `schemaVersion`, whitelist tên `SharedPreferences` hợp lệ và giới hạn dung lượng payload tối đa **2 MB** chống DoS bộ nhớ.
6. **Quyền riêng tư lớp phủ cảm ứng & màu sắc (`EdgeTouchGuardHelper` / `VisualStyleOverlayHelper`)**:
   - Dải chắn chạm mép màn hình và bộ lọc phong cách hình ảnh chỉ hoạt động cục bộ trên màn hình thiết bị; **không** ghi nhận, **không** chụp nội dung màn hình và **không** thu thập tọa độ thao tác của người dùng.

### Phạm vi Shizuku / Root (`su`) & Key Attestation

- Tính năng đọc thông số hệ thống (`Serial fastboot`, `SurfaceFlinger FPS`, `/proc/stat`, `/proc/cmdline`, `Bootloader`) hoạt động chỉ đọc.
- Các tinh chỉnh tối ưu qua **Shizuku** hoặc **Root** chỉ thực thi khi người dùng tự thao tác bật; toàn bộ mục **Kernel & Bypass** và **Ultra Boost** bị **khóa cứng** nếu thiết bị chưa có Root thực sự (`su uid=0`).
- Khóa kiểm tra **Hardware Key Attestation** (`infodev_attest_probe`) trong AndroidKeyStore được tạo tạm thời để đọc chứng chỉ TEE/StrongBox và xóa ngay sau khi hoàn tất.

### Bảng giải thích quyền hệ thống (Permissions)

| Quyền | Mục đích sử dụng |
| :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Kiểm tra/tải OTA GitHub (chỉ HTTPS), tải ảnh nền Game Hub (chống SSRF) và đo Ping thủ công |
| `ACCESS_WIFI_STATE` / `ACCESS_FINE_LOCATION` | Đọc SSID, BSSID, tần số và cường độ Wi-Fi |
| `READ_PHONE_STATE` | Đọc thông tin nhà mạng, Dual SIM và định danh thiết bị cục bộ (nếu OEM cho phép) |
| `BLUETOOTH_CONNECT` | Đọc trạng thái Bluetooth 4/5 và thiết bị âm thanh kết nối |
| `CAMERA` | Đọc thông số Camera2 API và bật/tắt đèn flash khi test phần cứng |
| `RECORD_AUDIO` | Chỉ kích hoạt thủ công khi người dùng chạy bài test Micro trong Phòng kiểm thử phần cứng (không ghi ngầm) |
| `POST_NOTIFICATIONS` | Hiển thị cảnh báo ngưỡng pin/nhiệt độ và thông báo trạng thái dịch vụ người dùng bật |
| `SYSTEM_ALERT_WINDOW` | Hiển thị **Cửa sổ nổi HUD**, **Không gian trò chơi**, **Chắn chạm mép (`EdgeTouchGuardHelper`)** và **Phong cách hình ảnh (`VisualStyleOverlayHelper`)** |
| `PACKAGE_USAGE_STATS` | Nhận diện game đang chạy ở tiền cảnh cho Auto Game Space |
| `ACCESS_NOTIFICATION_POLICY` | Bật/tắt chế độ **Không làm phiền (DND)** ở mức Chuẩn |
| `WRITE_SETTINGS` | Chỉnh độ sáng, khóa sáng thủ công và khóa xoay màn hình ở mức Chuẩn |
| `WAKE_LOCK` | Giữ tiến trình theo dõi/giám sát chạy ổn định khi người dùng chủ động bật |
| `READ_SYNC_SETTINGS` / `WRITE_SYNC_SETTINGS` | Tạm dừng và tự động khôi phục đồng bộ nền khi chơi game |
| `VIBRATE` | Kiểm tra mô-tơ rung trong mục Kiểm tra phần cứng |
| `REQUEST_INSTALL_PACKAGES` | Mở trình cài đặt APK hệ thống sau khi OTA đã xác minh tên miền & chữ ký số SHA-256 |
| `QUERY_ALL_PACKAGES` | Liệt kê ứng dụng, phân loại ABI & tự nhận diện game (`CATEGORY_GAME`) |
| `RECEIVE_BOOT_COMPLETED` | Chạy `BootRecoveryReceiver` để tự động khôi phục trạng thái gốc nếu máy tắt đột ngột khi đang Boost |
| `moe.shizuku.manager.permission.API_V23` | Đọc FPS/Stat/Serial Fastboot và tối ưu game qua Shizuku khi người dùng cấp quyền |

---

## 3. Báo cáo lỗ hổng bảo mật

Nếu phát hiện lỗ hổng bảo mật hoặc vấn đề quyền riêng tư trong ứng dụng hoặc website **InfoDev**, vui lòng báo cáo qua:
- **GitHub Issues / Security Advisories**: https://github.com/NgocNam2006/infodev/issues

Vui lòng đính kèm phiên bản InfoDev, dòng máy/ROM và các bước tái hiện để tác giả xử lý kịp thời.
