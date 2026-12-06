# QTax — Architecture Spec (`com.pmdeveloper.qtax`, v1.0.0)

- **Engine Reuse (`TECH-001`, `TECH-002`, `TECH-012`):** Bundled `libqtensor_ocr_jni.so` + lightweight `openthai22_text.qocr` (8.2 MB) + `openthai20_nlp_lite.qnlp` (30.4 MB) (`nativeLoadText` + `nativeLoadNlp`). `QTensorOcrNative` stays strictly in `com.qtensor.ocr`.
- **SME Tax Domain Features:**
  1. Scan Thai/EN Tax Invoices (`ใบกำกับภาษี / ใบเสร็จรับเงิน`) & Withholding Tax certificates (`หัก ณ ที่จ่าย`) 100% offline.
  2. **Clean Plain-Text Analyzer (`TaxInvoiceParser`, `KAIZEN-016`):** Unwraps `nativeRunTextFile` JSON, strips ALL HTML `<!-- BBOX -->`, Markdown, QR noise, and technical tags; extracts **13-digit Tax ID**, **Invoice No.**, **Vendor**, **Date**, **Subtotal**, **VAT 7%**, **WHT**, **Grand Total**, and auto-classifies `INPUT_VAT` vs `OUTPUT_VAT` vs `WHT`.
  3. **Persistent Attached Invoice Photos (`TaxVaultStore`):** Stores upright downscaled JPEGs (`maxSide <= 1440`, Q82) under `filesDir/invoices/`, with 1-tap Fit Screen / Zoom 100% inspection (`KAIZEN-008`).
  4. **VAT Overview & 11-Column Excel Export (`OcrExcelExporter`, `TECH-004`):** 1-viewport monthly Input VAT vs Output VAT, Net VAT Payable/Credit, WHT summary, and 1-tap `.xlsx` / UTF-8 CSV export.
- **Monetization:** Free 5 invoice scans/day (`DailyQuotaManager`) + One-Time Pro `qtax_pro_lifetime` (`฿199` / `$5.99`, Play Billing `8.0.0`).
- **Design System (`KAIZEN-009` + `KAIZEN-010`):** Executive SME Ceramic Light (`#F5F5F7`) / Carbon Dark (`#09090B`) + Single Executive Teal `#0F766E` (`#14B8A6` dark), 24dp monochrome vectors, ZERO emojis, 3-line Menu + EN/TH switcher.
