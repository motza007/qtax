# QA Report — QTax (v1.0.0, versionCode 1)
- **Device:** Samsung Galaxy S10 Lite (`SM-G770F`, `adb-RF8N30L7JBE-qFTOoF._adb-tls-connect._tcp`)
- **Build Tested:** Signed R8 `QTax-release.apk` (`31,344,192 B`, SHA-256 `F78D0E97FA0B3DEBDAEAD173121E97A5DBBC8A9A6A507AD83B020FA24C976126`, `targetSdk 36`, `minSdk 26`, `arm64-v8a`, `zipalign -c -P 16 4` exit `0`)
- **VERDICT:** PASS (Static + Crypto + 16 KB + Live R8 Install + Dual Model Load `nativeLoadText rc=0 nativeLoadNlp rc=0` + 0 Crashes + `HostParserTest` Thai Tax Invoice Extraction Verified; live unlocked foreground screenshot capture pending screen PIN unlock)

## Verification Summary
- `aapt2 dump badging`: `com.pmdeveloper.qtax`, `versionCode='1'`, `versionName='1.0.0'`, `targetSdkVersion:'36'`, `arm64-v8a`, permissions strictly `CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `BILLING` (zero `READ_MEDIA_IMAGES`).
- `jarsigner -verify`: `jar verified.` (`JARSIGNER_EXIT=0`) on `QTax-release.aab` (`31,122,752 B`, SHA-256 `91F345DC41047E60DBE592508148C4DD1FC526FD2BFCCE4A792B9E30BD44C077`).
- `apksigner verify`: `CN=PM.Developer, OU=QTax`, SHA-256 `2ede07486f41ae1dc582223cc050c1f17eab37b27678d7d1436635b6faf2158c` (`APKSIGNER_EXIT=0`).
- `zipalign -c -P 16 4`: `ZIPALIGN_16KB_EXIT=0`.
- Live S10 Lite R8 Launch: Installed cleanly, launched `com.pmdeveloper.qtax/.MainActivity`, `logcat` confirmed `QTaxAI : nativeLoadText rc=0 nativeLoadNlp rc=0`, crash buffer empty (**0 crashes**). Device screen became PIN-locked (`com.android.systemui`) before unlocked foreground screenshots could be captured.
- Host Parser Verification (`HostParserTest` on `TaxInvoiceParser.parse()` with real JSON+BBOX+Markdown+QR payload): Confirmed `DOC_TYPE=INPUT_VAT`, `TAX_ID=0105560123456`, `INVOICE_NO=INV-2026-0088`, `SUBTOTAL=1000.0`, `VAT=70.0`, `TOTAL=1070.0`, `HAS_JSON=false`, `HAS_BBOX=false`, `HAS_NLP=false`.
- Store Graphics: `icon_512.png`, `feature_graphic_1024x500_en/th.png`, and `en/01..04.png` + `th/01..04.png` visually inspected via `read_file`.
