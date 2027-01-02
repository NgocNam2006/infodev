# Bản quyền & Miễn trừ trách nhiệm pháp lý (Copyright & Legal Disclaimer)

*Áp dụng thống nhất cho **Ứng dụng Android InfoDev (`com.infodev`)**, **Mã nguồn GitHub (`NgocNam2006/infodev`)** và **Trang web giới thiệu chính thức (`https://ngocnam2006.github.io/infodev`)**.*

---

## 1. Bản quyền & Sở hữu trí tuệ (Copyright)

- **Phần mềm**: **InfoDev — Thông tin thiết bị** (`com.infodev`)
- **Trang web chính thức**: [ngocnam2006.github.io/infodev](https://ngocnam2006.github.io/infodev) (`docs/`)
- **Tác giả & Chủ sở hữu bản quyền**: **Hồ Ngọc Nam (NgocNam2006)** — `© 2026–2027`
- **Giấy phép mã nguồn mở**: Phát hành theo **MIT License** — xem toàn văn tại [LICENSE](LICENSE). Giấy phép MIT áp dụng cho mã nguồn ứng dụng Android, Jetpack Glance Widgets, tài liệu đi kèm và toàn bộ mã nguồn HTML/CSS/JS của website giới thiệu.
- **Nhãn hiệu bên thứ ba**: Mọi tên thương hiệu, vi xử lý, hệ điều hành, giao diện và dịch vụ được hiển thị trên ứng dụng hoặc trang web (bao gồm *Android, Google Play, Jetpack Compose, Qualcomm, Snapdragon, Adreno, MediaTek, Dimensity, Mali, Immortalis, Samsung, Exynos, Xiaomi, Redmi, HyperOS, MIUI, ColorOS, OriginOS, MoMo, VietQR, Napas 247, Shizuku, GitHub...*) đều thuộc quyền sở hữu hợp pháp của các chủ sở hữu tương ứng. Việc hiển thị chỉ phục vụ mục đích mô tả thông số phần cứng hoặc tương thích kỹ thuật, **không** hàm ý liên kết chính thức hay được tài trợ bởi các hãng trên.

---

## 2. Miễn trừ trách nhiệm pháp lý (Legal Disclaimer)

1. **Cung cấp nguyên trạng ("AS IS")**:
   Ứng dụng InfoDev, mã nguồn và website giới thiệu được cung cấp theo nguyên trạng, **không kèm theo bất kỳ bảo đảm nào** (rõ ràng hay ngụ ý), bao gồm nhưng không giới hạn ở tính thương mại, sự phù hợp cho một mục đích cụ thể hoặc độ chính xác tuyệt đối trên mọi thiết bị và cấu hình ROM.

2. **Độ chính xác của thông số kỹ thuật & Định danh**:
   - Các thông số phần cứng (CPU, GPU, % GPU, FPS thực qua SurfaceFlinger, RAM, Lưu trữ, Pin, Mạng, Máy ảnh `Camera2`/`Quad-Bayer`, Cảm biến, Nhiệt độ `Thermal Zones`), phần mềm (`ROM Stock` / `ROM Mod` / `Base`), trạng thái Bootloader (`cmdline`, `vbmeta`, `Hardware Key Attestation TEE`), và thông tin định danh (`Baseband`, `Kernel`, `Hardware version`, `Ngày kích hoạt`, `Serial fastboot`, `IMEI 1/2`, `S/N`) đều được truy vấn trực tiếp từ Android API, HAL phần cứng và thuộc tính hệ thống của nhà sản xuất (OEM).
   - Trên một số thiết bị hoặc bản ROM tùy chỉnh (ROM Mod, Keybox/Spoof, hạn chế SELinux/Camera2 HAL đối với ứng dụng bên thứ ba), hệ thống có thể ẩn, làm tròn hoặc thay đổi giá trị trả về. Mọi kết quả chỉ mang tính **tham khảo kỹ thuật** và đối chiếu chéo.

3. **Phân quyền Chuẩn, Shizuku (ADB), Root (`su`) & Game Space**:
   - **Quyền Android Chuẩn**: Các quyền như `SYSTEM_ALERT_WINDOW` (Cửa sổ nổi HUD / Không gian trò chơi / Chắn chạm mép `EdgeTouchGuardHelper` / Bộ lọc màu `VisualStyleOverlayHelper`), `PACKAGE_USAGE_STATS` (nhận diện game đang mở), `ACCESS_NOTIFICATION_POLICY` (Không làm phiền - DND), `WRITE_SETTINGS` (Độ sáng, Khóa sáng, Khóa xoay), `RECORD_AUDIO` (chỉ bật thủ công khi test Micro) chỉ hoạt động khi người dùng tự nguyện cấp phép và không ghi log dữ liệu cá nhân.
   - **Quyền Shizuku (`ADB shell`)**: Chỉ kích hoạt khi người dùng tự kết nối Shizuku để đọc sâu thông số (`Serial fastboot`, `SurfaceFlinger FPS`, `% CPU /stat`) hoặc áp dụng các tinh chỉnh Game Hub / Game Space hợp lệ của Android (như `Private DNS`, `Peak Refresh Rate`, `Window Blur`, `Fixed Performance`, `Wi-Fi Low-Latency`, `Render Downscale`, biên dịch AOT). Người dùng có thể tắt hoặc đưa về mặc định bất cứ lúc nào.
   - **Quyền Root (`su uid=0`) — Mặc định bị khóa**: Các tính năng can thiệp sâu Kernel/Phần cứng (`Ultra Boost`, `CPU Governor`, trần xung CPU, `GPU Max Boost`, `I/O Scheduler`, `TCP Congestion BBR`, `PageCache`, `Bypass Charging`) được **khóa cứng** và chỉ mở khi thiết bị đã xác thực Root (`su uid=0`). Tác giả **không chịu bất kỳ trách nhiệm pháp lý nào** đối với tình trạng quá nhiệt, hao pin, mất bảo hành, mất dữ liệu, xung đột phần mềm hoặc hư hỏng phát sinh từ việc người dùng tự ý kích hoạt Root, mở khóa Bootloader, cài đặt ROM bên thứ ba hoặc thay đổi thông số phần cứng.

4. **Website, Tải xuống & Cập nhật OTA**:
   - Website tĩnh `ngocnam2006.github.io/infodev` không lưu trữ cookie theo dõi hay thu thập dữ liệu người dùng; dữ liệu phát hành APK và tính năng OTA trong ứng dụng kết nối trực tiếp tới GitHub API chính thức của dự án (`NgocNam2006/infodev`) qua **HTTPS bắt buộc**, kiểm tra whitelist tên miền và **đối chiếu chứng chỉ SHA-256 chữ ký số APK** trước khi cài đặt.
   - Vui lòng chỉ tải tệp cài đặt `.apk` từ trang **GitHub Releases chính thức** của `NgocNam2006/infodev` hoặc website `ngocnam2006.github.io/infodev`. Tác giả không chịu trách nhiệm đối với các bản chỉnh sửa lại (repack/mod) từ nguồn bên thứ ba.

5. **Ủng hộ phát triển (Donate)**:
   Mọi khoản đóng góp thông qua MoMo / VietQR / Napas 247 đều hoàn toàn tự nguyện nhằm hỗ trợ chi phí duy trì và phát triển dự án mã nguồn mở, không tạo ra quan hệ mua bán thương mại hay cam kết bảo hành dịch vụ.
