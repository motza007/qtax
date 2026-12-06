package com.pmdeveloper.qtax;

/**
 * Structured SME Thai/EN tax invoice, VAT 7%, or WHT certificate record
 * with clean readable text details and attached private photo path.
 */
public class TaxRecord {
    public String id;
    public String docType;     // INPUT_VAT, OUTPUT_VAT, WHT
    public String docReason;   // Matched keyword cue
    public String vendorName;
    public String taxId;       // 13-digit Tax ID
    public String invoiceNo;
    public String dateText;
    public double subtotal;
    public double vatRate;     // 7.0 or 0.0
    public double vatAmount;
    public double whtAmount;
    public double grandTotal;
    public String detailText;  // Clean human-readable lines only
    public String imagePath;   // Persistent JPEG under filesDir/invoices/
}
