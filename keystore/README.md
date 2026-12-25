# Chữ kí cố định (signing key)

Thư mục này giữ khoá kí dùng chung cho bản build trên máy và trên GitHub Actions.

- Tệp khoá: `panels-release.p12` (định dạng PKCS12)
- Alias: `panels`
- Mật khẩu khoá và mật khẩu key: `PanelsAssist2026`
- Hiệu lực: 25/12/2026 → 17/12/2056
- Chủ: `CN=Panels Assistive, OU=Android, O=M-Sang02, C=VN`
- Vân tay SHA-256:
  `D1:FF:2E:5A:6E:2E:5F:90:CA:F9:AA:BB:AA:BA:19:9A:62:E0:39:08:67:BC:61:DF:DD:B1:42:FC:41:51:41:33`

Lệnh đọc lại thông tin khoá (cần JDK):

```
keytool -list -v -keystore keystore/panels-release.p12 -storetype PKCS12 -storepass PanelsAssist2026
```

Sao lưu hai tệp `panels-release.p12` và `panels-cert.pem` ở nơi an toàn.
Mất khoá này thì không cập nhật đè lên bản đã cài được nữa.
Không đổi mật khẩu hay alias sau khi đã phát hành, trừ khi chấp nhận gỡ app một lần.
