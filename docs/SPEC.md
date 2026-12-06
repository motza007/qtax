# QTax — Architecture Spec (`com.pmdeveloper.qtax`, v1.1.0)

- **Engine Reuse (`TECH-001`, `TECH-002`, `TECH-012`, `TECH-013`):** Bundled `libqtensor_ocr_jni.so` + lightweight `openthai22_text.qocr` (8.2 MB) + `openthai20_nlp_lite.qnlp` (30.4 MB) (`nativeLoadText` + `nativeLoadNlp`). `QTensorOcrNative` stays strictly in `com.qtensor.ocr`.
- **Personal Income Tax (`ภ.ง.ด.90/91`) Engine (`ThaiTaxCalculator`):**
  - Progressive 0%–35% Thai PIT brackets, `40(1)` salary (50% max `100,000`) vs `40(8)` merchant/freelance (60% expense), `60,000` personal allowance, capped itemized deductions (`INSURANCE` 100k, `HOME_LOAN` 100k, `FUND_SSO` 300k, `E_RECEIPT` 50k, `DONATION_2X` 2x capped at 10%), plus `50 ทวิ` (`TAVI_50`) income & tax credit aggregation -> **Estimated Refund / Tax Payable**.
- **SME Tax (`ภ.พ.30` & `ภ.ง.ด.3/53`) Engine (`TaxInvoiceParser` & `TaxVaultStore`):**
  - Classifies 6 document types (`INPUT_VAT`, `OUTPUT_VAT`, `WHT`, `NON_VAT_EXPENSE`, `TAVI_50`, `DEDUCTION`).
  - Supports WHT **1% / 2% / 3% / 5%** split by **PND.3 (Individual)** vs **PND.53 (Corporate)**, full vs non-VAT cash/abbreviated receipts, 5-digit **Branch codes (`00000`)**, **Tax Period (`MM/YYYY`)**, 13-digit Tax ID, Invoice No., persistent EXIF-corrected attached photos, and **14-column accountant-ready `.xlsx` / CSV export**.
- **Clean Output (`KAIZEN-016`) & Bilingual UI (`KAIZEN-009/010`):** Zero raw JSON, zero `<!-- BBOX -->`, zero Markdown, zero developer jargon; Executive Teal `#0F766E` / `#14B8A6`, 100% EN/TH switcher, Play Billing `8.0.0` (`qtax_pro_lifetime`).
