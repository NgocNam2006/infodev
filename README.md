# InfoDev — Thông tin thiết bị (`v0.4.4.2`)

**InfoDev** (`com.infodev`) là ứng dụng Android Native viết bằng **Kotlin**, **Jetpack Compose (Material 3)** và **Jetpack Glance**, sử dụng ngôn ngữ thiết kế **Dark Bento Telemetry** để giám sát phần cứng, hệ thống, kiểm tra ROM Mod/Stock, Bootloader TEE, cảm biến/nhiệt độ, tối ưu chơi game (Game Hub & Game Space) và hỗ trợ **9 Widget màn hình chính dạng module**.

- **Website chính thức**: [https://ngocnam2006.github.io/infodev](https://ngocnam2006.github.io/infodev)
- **Tải APK chính thức**: [GitHub Releases](https://github.com/NgocNam2006/infodev/releases)

---

## Tính năng nổi bật (12 Tab trong Menu `☰`)

1. **Tổng quan**: Tên máy thương mại, ô **Mã máy** & **Serial Fastboot** (qua Shizuku/Root, chạm để sao chép), ROM & Base, thời gian hoạt động (`d/h/m/s`), RAM, Lưu trữ, CPU Telemetry, Pin, Mạng, Màn hình và Ứng dụng.
2. **Phần cứng**: Tách riêng **Tên CPU** & **Mã CPU** (Snapdragon / Dimensity / Exynos...), cụm nhân CPU, **GPU** từ `GL_RENDERER` (Vulkan/OpenGL ES), Màn hình (Hz, ppi, HDR), RAM/ZRAM, Bluetooth, Audio/Video Codecs, NFC/UWB/USB/Sinh trắc học.
3. **Giám sát hệ thống (`0.75s/lần`)**: Biểu đồ nhật ký thời gian thực theo 6 khung thời gian **`1m, 2m, 5m, 10m, 15m, 30m`** cho CPU (Theo cụm / Theo lõi), GPU, Bộ nhớ, Pin, Mạng và Nhiệt độ.
4. **Pin & Năng lượng**: %, nhiệt độ pin, dòng điện (mA), điện áp (V), công suất (W), dung lượng thiết kế và chu kỳ sạc.
5. **Mạng & SIM**: Wi-Fi (SSID, BSSID, tần số, kênh, chuẩn, DHCP, IPv4/IPv6) và Di động / Dual SIM.
6. **Cảm biến & Nhiệt độ**: Toàn bộ cảm biến HAL + giá trị trực tiếp (`X/Y/Z`, `lux`, `°C`...) và **Thermal Zones** (`/sys/class/thermal/thermal_zone*`).
7. **Máy ảnh**: Camera2 API + nhận diện **Quad-Bayer 4-in-1** (`50 MP`, `20 MP`...), tách rõ **Cảm biến gốc (Max Res)** và **Megapixel hiệu dụng**.
8. **Ứng dụng**: Danh sách ứng dụng đã cài, tìm kiếm theo tên/package, phân loại game (`CATEGORY_GAME`), dung lượng APK và công tắc **Hiện/Ẩn ứng dụng hệ thống**.
9. **Kiểm tra & Cửa sổ nổi (HUD)**: Test điểm chết màn hình, đa chạm kèm **Touch Sampling Rate (Hz)**, rung, đèn flash, loa (880Hz), tiệm cận và **Cửa sổ nổi (Floating Monitor)** hiển thị `FPS` (SurfaceFlinger), `CPU %` + `°C CPU`, `% GPU` (tự ẩn nếu N/A), `RAM %`, `°C Pin` và `mA`.
10. **Game Hub & Không gian trò chơi (Game Space)**:
    - **Không gian trò chơi (Overlay cạnh trái)**: Thanh vuốt/bấm cố định bên mép trái (bấm ra ngoài để đóng), tự bật/tắt theo game đang chơi, chỉ ghi log FPS khi hồ sơ game yêu cầu. Có 3 chế độ **`Cân bằng` • `Boost ⚡ [Shizuku]` • `Ultra 🔥 [Root 🔒]`**.
    - **3 tầng quyền rõ ràng đồng bộ giữa Game Hub & Game Space**:
      - **Chuẩn (Không cần Shizuku/Root)**: Chỉnh & Khóa độ sáng (`WRITE_SETTINGS`), Khóa xoay màn hình, Chống làm phiền (DND), Tập trung 1 chạm, Đo Touch Sampling Rate (Hz), Đo Ping 10 gói & Packet Loss %, Test tốc độ đọc I/O (MB/s), Giữ sáng màn hình, Tâm ngắm ảo & Floating HUD.
      - **Shizuku**: `Boost ⚡`, Kịch bản Mát máy, Fixed Performance Mode, Wi-Fi Low-Latency, Tắt Window Blur, Tạm dừng Auto-Sync, Chạm & Chống vuốt cạnh, Private DNS (`1.1.1.1` / `Google` / `AdGuard`), Tần số quét (`60/90/120/Auto`), Render Downscale (`100%–60%`), Driver ANGLE, Compile AOT và Dọn RAM/Cache.
      - **Root 🔒 (`su uid=0`, khóa cứng nếu chưa Root)**: `Ultra Boost 🔥`, CPU Governor (`performance`/`schedutil`), Trần xung CPU, GPU Max Boost, Dọn PageCache, I/O Scheduler, TCP Congestion (`BBR`), Sạc Bypass.
    - **Hồ sơ riêng từng game & Xuất thẻ kết quả**: Lưu cấu hình FPS/Render/Auto-HUD/Auto-Log theo từng package và xuất ảnh thẻ phiên chơi game.
11. **Hệ thống & ROM**: Nhận diện **ROM Stock** / **ROM Mod** (`hypervs`, `hyperur`, `projectryuu`, `xiaomi.eu`, `vsteam`...) kèm `(Base: <mã gốc>)`, kiểm tra Bootloader xuyên sâu (`cmdline`, `vbmeta`, `veritymode`, **Hardware Key Attestation TEE** chống spoof Keybox), **Baseband**, **Kernel**, **Phiên bản phần cứng**, **Ngày kích hoạt thiết bị**, **Serial Fastboot**, cùng mục **IMEI 1 / IMEI 2 / S/N** mặc định ẩn (có nút Hiện & Copy).
12. **Copyright & Donate**: Thông tin bản quyền, QR Donate MoMo (VietQR / Napas 247) và **GitHub OTA Updater** (đọc Markdown Changelog, tải APK và cài đặt trực tiếp).

---

## 9 Widget màn hình chính (Jetpack Glance)

Tất cả Widget đều có ảnh xem trước mẫu (`previewLayout`), bo góc dạng module và nút làm mới `↻`:
- `Thông tin thiết bị` • `Pin & Dòng điện` • `CPU & Xung nhịp` • `RAM & Lưu trữ`
- `Mạng & Kết nối` • `Tổng quan thiết bị` • `Kiểu terminal (4x2)` • `RAM sử dụng (2x1)` • `Tổng quan về thiết bị Bento (4x2)`

---

## Build & Ký Keystore trên GitHub Actions

- **APK Release** ([.github/workflows/android.yml](.github/workflows/android.yml)): Tự động chạy `gradle assembleRelease`, ký APK bằng keystore từ Secrets và tạo GitHub Release khi có tag `v*`.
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
