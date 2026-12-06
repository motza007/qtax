# QTax Production Release Checklist (`com.pmdeveloper.qtax`)

- **Developer:** `PM.Developer` (`4674917186032183887`) | **GitHub:** `https://github.com/motza007/qtax`
- **Website:** `https://motza007.github.io` | **Privacy Policy:** `https://gist.github.com/motza007/539ffe1c94260fbb2851d912a93d6d9b`

## Verified Green — v1.0.0, versionCode 1 (Ready for Lane B Play Console Queue)
- [x] **Release AAB:** `QTax-release.aab` (`31,122,752 B`, SHA-256 `91F345DC41047E60DBE592508148C4DD1FC526FD2BFCCE4A792B9E30BD44C077`, `jarsigner -verify` passed).
- [x] **Release APK:** `QTax-release.apk` (`31,344,192 B`, SHA-256 `F78D0E97FA0B3DEBDAEAD173121E97A5DBBC8A9A6A507AD83B020FA24C976126`).
- [x] **Upload Signing Cert:** `release-keystore/qtax-release-upload.jks` (`CN=PM.Developer, OU=QTax`, SHA-256 `2ede07486f41ae1dc582223cc050c1f17eab37b27678d7d1436635b6faf2158c`).
- [x] **16 KB Alignment:** `useLegacyPackaging = false`, `zipalign -c -P 16 4` exited `0`.
- [x] **Billing SKU:** `qtax_pro_lifetime` (`pro-lifetime`, `฿199` / `$5.99`, Play Billing `8.0.0`).
- [x] **Play Store Graphics (`playstore_assets/`):** `icon_512.png`, `feature_graphic_1024x500_en/th.png`, `en/01..04.png`, `th/01..04.png`.
