package com.pmdeveloper.qtax;

/**
 * Structured Thai Personal & SME tax document record:
 * Supports INPUT_VAT, OUTPUT_VAT, WHT (1/2/3/5%, PND.3/53), NON_VAT_EXPENSE, TAVI_50, and DEDUCTION.
 */
public class TaxRecord {
    public String id;
    public String docType;       // INPUT_VAT, OUTPUT_VAT, WHT, NON_VAT_EXPENSE, TAVI_50, DEDUCTION
    public String docReason;     // Matched keyword cue
    public String vendorName;
    public String taxId;         // 13-digit Tax ID
    public String branchCode;    // "00000" (Head Office) or 5-digit branch
    public String invoiceNo;
    public String dateText;
    public String taxPeriod;     // MM/YYYY (e.g. 12/2026)
    public double subtotal;
    public double vatRate;       // 7.0 or 0.0
    public double vatAmount;
    public double whtRate;       // 0.0, 1.0, 2.0, 3.0, 5.0
    public double whtAmount;
    public String whtForm;       // PND3 or PND53
    public String deductionType; // INSURANCE, HOME_LOAN, FUND_SSO, DONATION_2X, E_RECEIPT, OTHER_DEDUCT
    public double grandTotal;
    public String detailText;    // Clean human-readable lines only (KAIZEN-016)
    public String imagePath;     // Persistent JPEG under filesDir/invoices/
}
