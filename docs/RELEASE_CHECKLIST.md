# QTax Production Release Checklist (`com.pmdeveloper.qtax`)

- **Developer:** `PM.Developer` (`4674917186032183887`) | **GitHub:** `https://github.com/motza007/qtax`
- **Website:** `https://motza007.github.io` | **Privacy Policy:** `https://gist.github.com/motza007/539ffe1c94260fbb2851d912a93d6d9b`

## Verified Green — v1.1.0, versionCode 2 (Ready for Lane B Play Console Queue)
- [x] **Release AAB:** `QTax-release.aab` (`31,142,863 B`, SHA-256 `849829CF694561BE314DFB33C7FC1E230FF589CF8BD33DA5FC2E70D2E1A7EEDA`, `jarsigner -verify` passed).
- [x] **Release APK:** `QTax-release.apk` (`31,360,580 B`, SHA-256 `3874322525E24CC530DCD0EF87A17833E122A8B87664AF491B619A8BE8317829`).
- [x] **Upload Signing Cert:** `release-keystore/qtax-release-upload.jks` (`CN=PM.Developer, OU=QTax`, SHA-256 `2ede07486f41ae1dc582223cc050c1f17eab37b27678d7d1436635b6faf2158c`).
- [x] **16 KB Alignment:** `useLegacyPackaging = false`, `zipalign -c -P 16 4` exited `0`.
- [x] **Billing SKU:** `qtax_pro_lifetime` (`pro-lifetime`, `฿199` / `$5.99`, Play Billing `8.0.0`).
- [x] **Play Store Graphics (`playstore_assets/`):** `icon_512.png`, `feature_graphic_1024x500_en/th.png`, `en/01..04.png`, `th/01..04.png`.
