# QA Report — QTax (v1.1.0, versionCode 2)
- **Device:** Samsung Galaxy S10 Lite (`SM-G770F`, `adb-RF8N30L7JBE-qFTOoF._adb-tls-connect._tcp`)
- **Build Tested:** Signed R8 `QTax-release.apk` (`31,360,580 B`, SHA-256 `3874322525E24CC530DCD0EF87A17833E122A8B87664AF491B619A8BE8317829`, `targetSdk 36`, `minSdk 26`, `arm64-v8a`, `zipalign -c -P 16 4` exit `0`)
- **VERDICT:** PASS (Static + Crypto + 16 KB + Live R8 Install/Launch `548 ms` + Dual Model Load `nativeLoadText rc=0 nativeLoadNlp rc=0` + 0 Crashes + `HostTaxSuiteTest` 8/8 Tax Scenarios Verified)

## Verification Summary
- `aapt2 dump badging`: `com.pmdeveloper.qtax`, `versionCode='2'`, `versionName='1.1.0'`, `targetSdkVersion:'36'`, `arm64-v8a`, zero `READ_MEDIA_IMAGES`.
- `jarsigner -verify`: `jar verified.` (`JARSIGNER_EXIT=0`) on `QTax-release.aab` (`31,142,863 B`, SHA-256 `849829CF694561BE314DFB33C7FC1E230FF589CF8BD33DA5FC2E70D2E1A7EEDA`).
- `apksigner verify`: `CN=PM.Developer, OU=QTax`, SHA-256 `2ede07486f41ae1dc582223cc050c1f17eab37b27678d7d1436635b6faf2158c` (`APKSIGNER_EXIT=0`).
- `zipalign -c -P 16 4`: `ZIPALIGN_16KB_EXIT=0`.
- `HostTaxSuiteTest` (`8/8` groups PASS): Verified `INPUT_VAT` (`1,000 + 70 = 1,070`, Tax ID `0105560123456`, Branch `00001`, Period `12/2026`, `KAIZEN-016` zero JSON/BBOX/Markdown/NLP), `OUTPUT_VAT` (`2,140 -> 140 VAT`), `WHT PND3 3%` & `PND53 2%`, `NON_VAT_EXPENSE`, `TAVI_50`, `DEDUCTION` (`INSURANCE` & `DONATION_2X`), and `ThaiTaxCalculator` 0–35% bracket accuracy (`฿600k` gross -> `฿370k` taxable -> `฿14,500` tax - `฿35k` withheld = `-฿20,500` refund; `฿1.2M` taxable -> `฿165,000` tax at `25%` bracket).
- Live S10 Lite R8 Launch: Cold start `548 ms`, `QTaxAI : nativeLoadText rc=0 nativeLoadNlp rc=0`, **0 crashes** (device screen PIN-locked so interactive unlocked screenshots remain pending screen unlock).
