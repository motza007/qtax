package com.pmdeveloper.qtax;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary for Thai Personal (90/91) + SME (PP.30 / PND.3-53) Tax Vault.
 */
public final class AppLang {
    private static final String PREFS = "qtax_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free today %d/5 · 100%% Offline", "ฟรีวันนี้ %d/5 · ออฟไลน์ 100%%");
        m.put("Pro Active · 100% Offline", "Pro พร้อมใช้งาน · ออฟไลน์ 100%");
        m.put("Scan", "สแกนบิลภาษี");
        m.put("Tax Summary", "สรุปภาษี");
        m.put("Vault", "แฟ้มภาษี");
        m.put("Vault (%d)", "แฟ้มภาษี (%d)");
        m.put("Personal & SME Thai Tax Vault", "แฟ้มภาษีบุคคลธรรมดา & ธุรกิจ SME");
        m.put("Scan tax invoices, 50 Tavi, WHT (1-5%) & tax deductions offline. Calculate 0-35% brackets & export 14-col Excel.",
                "สแกนใบกำกับภาษี 50 ทวิ หัก ณ ที่จ่าย (1-5%) และเอกสารลดหย่อน ออฟไลน์ 100% คำนวณภาษี 0-35% ส่งออก Excel ส่งบัญชี");
        m.put("Select Tax Document", "เลือกรูปบิล / เอกสารภาษี");
        m.put("Take Document Photo", "ถ่ายรูปใบกำกับ / บิลลดหย่อน");
        m.put("Add Manual Entry", "จดรายการภาษีเอง");
        m.put("Reading tax document offline...", "กำลังอ่านข้อมูลเอกสารภาษี...");
        m.put("Latest: %s · %s", "ล่าสุด: %s · %s");

        m.put("Personal (90/91)", "บุคคลธรรมดา (90/91)");
        m.put("SME (VAT & WHT)", "ธุรกิจ (VAT & หัก ณ ที่จ่าย)");
        m.put("Annual Income (Tap to edit)", "รายได้ทั้งปี (แตะเพื่อแก้ไข)");
        m.put("Deductions Eligible", "ยอดลดหย่อนที่ใช้สิทธิได้");
        m.put("Salary 40(1) · 50%", "เงินเดือน 40(1) เหมา 50%");
        m.put("Merchant 40(8) · 60%", "ค้าขาย/ฟรีแลนซ์ 40(8) 60%");
        m.put("Income from 50 Tavi", "รายได้จาก 50 ทวิในแฟ้ม");
        m.put("Std Expense + Personal 60k", "หักค่าใช้จ่าย + ส่วนตัว 60,000");
        m.put("Taxable Income (%d%% Bracket)", "เงินได้สุทธิ (ฐานภาษี %d%%)");
        m.put("Estimated Tax / Withheld", "ภาษีคำนวณ / ถูกหัก 50 ทวิไว้แล้ว");
        m.put("Estimated Tax Refund", "ประมาณการเงินภาษีคืน");
        m.put("Estimated Tax Payable", "ประมาณการภาษีที่ต้องจ่ายเพิ่ม");
        m.put("Set Annual Income (THB/USD)", "กรอกรายได้รวมทั้งปี (นอกเหนือจาก 50 ทวิ)");
        m.put("Base annual salary or sales before adding scanned 50 Tavi slips:", "รายได้ประจำทั้งปี หรือยอดขายรวมก่อนรวมใบ 50 ทวิที่สแกน:");
        m.put("Save Income", "บันทึกรายได้");

        m.put("Input VAT (Credit)", "ภาษีซื้อ (เครดิตภาษี)");
        m.put("Output VAT (Sales)", "ภาษีขาย");
        m.put("Net VAT Payable (PP.30)", "ภาษีมูลค่าเพิ่มที่ต้องจ่าย (ภ.พ.30)");
        m.put("VAT Credit Carry (PP.30)", "เครดิตภาษีซื้อคงเหลือ (ภ.พ.30)");
        m.put("WHT PND.3 (Individual)", "หัก ณ ที่จ่าย ภ.ง.ด.3 (บุคคล)");
        m.put("WHT PND.53 (Corporate)", "หัก ณ ที่จ่าย ภ.ง.ด.53 (นิติบุคคล)");
        m.put("Non-VAT Business Expense", "รายจ่ายไม่มี VAT (บิลเงินสด/ย่อ)");
        m.put("Documents in Period", "จำนวนเอกสารในงวดนี้");

        m.put("Export Excel (.xlsx)", "ส่งออก Excel (.xlsx)");
        m.put("CSV", "CSV");
        m.put("Share", "แชร์ส่งบัญชี");
        m.put("Saved Invoices (%d)", "เอกสารในแฟ้มทั้งหมด (%d)");
        m.put("No documents yet — scan a tax bill, 50 Tavi, or deduction slip", "ยังไม่มีเอกสาร — สแกนบิลภาษี 50 ทวิ หรือเอกสารลดหย่อนได้เลย");
        m.put("No entries match this filter", "ไม่พบเอกสารในหมวดนี้");
        m.put("Clear All", "ล้างทั้งหมด");
        m.put("All", "ทั้งหมด");

        m.put("Input VAT", "ภาษีซื้อ");
        m.put("Output VAT", "ภาษีขาย");
        m.put("WHT", "หัก ณ ที่จ่าย");
        m.put("Non-VAT Expense", "บิลไม่มี VAT");
        m.put("50 Tavi", "50 ทวิ");
        m.put("Deduction", "ลดหย่อนภาษี");

        m.put("Insurance", "เบี้ยประกัน");
        m.put("Home Loan Interest", "ดอกเบี้ยบ้าน");
        m.put("RMF / ThaiESG / SSO", "กองทุน/ประกันสังคม");
        m.put("Donation (2x)", "บริจาค (ลดหย่อน 2 เท่า)");
        m.put("Easy E-Receipt", "Easy E-Receipt");
        m.put("Other Deduction", "ลดหย่อนอื่นๆ");

        m.put("PND.3 (Individual)", "ภ.ง.ด.3 (บุคคล)");
        m.put("PND.53 (Corporate)", "ภ.ง.ด.53 (บริษัท)");

        m.put("Confirm Tax Document", "ตรวจสอบเอกสารภาษี");
        m.put("Vendor / Company", "ชื่อบริษัท / ร้านค้า / ผู้จ่ายเงิน");
        m.put("Tax ID", "เลขประจำตัวผู้เสียภาษี (13 หลัก)");
        m.put("Branch", "สาขา (เช่น 00000)");
        m.put("Invoice No.", "เลขที่เอกสาร / ใบกำกับ");
        m.put("Date", "วันที่");
        m.put("Tax Period", "งวดภาษี");
        m.put("Tax Form", "แบบฟอร์มภาษี");
        m.put("Doc Type", "ประเภทเอกสาร");
        m.put("Subtotal", "ยอดก่อนภาษี");
        m.put("VAT 7%", "ภาษี VAT 7%");
        m.put("WHT Rate", "อัตราหัก ณ ที่จ่าย");
        m.put("Grand Total", "ยอดรวมสุทธิ");
        m.put("Auto 7% VAT", "คำนวณ VAT 7% อัตโนมัติ");
        m.put("Invoice Details", "รายละเอียดเอกสาร");
        m.put("Attached Document Photo", "รูปเอกสารที่แนบ");
        m.put("Tap photo to zoom", "แตะที่รูปเพื่อขยายเต็มจอ");
        m.put("No photo attached", "ไม่มีรูปแนบในรายการนี้");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Save to Vault", "บันทึกเข้าแฟ้มภาษี");
        m.put("Save Changes", "บันทึกการแก้ไข");
        m.put("Saved to VAT vault", "บันทึกลงแฟ้มภาษีเรียบร้อยแล้ว");
        m.put("Edit", "แก้ไข");
        m.put("Delete", "ลบรายการ");
        m.put("Close", "ปิด");
        m.put("Cancel", "ยกเลิก");
        m.put("Matched: %s", "วิเคราะห์จากคำว่า: %s");

        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Carbon Dark", "สลับเป็นธีม Carbon Dark");
        m.put("Switch to Ceramic Light", "สลับเป็นธีม Ceramic Light");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QTax Pro (%s Lifetime)", "ปลดล็อก QTax Pro (%s ตลอดชีพ)");
        m.put("QTax Pro Active (Unlimited)", "QTax Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Tax AI Engine", "สถานะระบบอ่านเอกสารภาษีออฟไลน์");
        m.put("Preparing offline Thai/EN tax engine...", "กำลังเตรียมระบบอ่านเอกสารภาษีออฟไลน์...");
        m.put("Thai/EN Tax AI Ready 100%", "ระบบอ่านภาษีไทย-อังกฤษ พร้อมใช้งาน 100%");
        m.put("Failed to load AI model: %s", "โหลดโมเดลไม่สำเร็จ: %s");
        m.put("All tax documents stay 100% on-device. Zero cloud uploads.", "ข้อมูลภาษีและรูปเอกสารอยู่บนเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์");

        m.put("Exported Excel to Downloads/%s", "ส่งออก Excel ไปที่ Downloads/%s สำเร็จ");
        m.put("Exported CSV to Downloads/%s", "ส่งออก CSV ไปที่ Downloads/%s สำเร็จ");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้ครบโควตาฟรีวันนี้ (5/5) — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("No invoices to export yet", "ยังไม่มีเอกสารภาษีให้ส่งออก");
        m.put("Unlock QTax Pro (%s · One-Time)", "ปลดล็อก QTax Pro (%s · จ่ายครั้งเดียว)");
        m.put("Own Thailand's complete Personal & SME tax vault forever — unlimited scans & 14-col Excel export.",
                "แฟ้มภาษีบุคคลธรรมดาและ SME ตลอดชีพ — สแกนไม่จำกัด พร้อมตารางบัญชี 14 คอลัมน์");
        m.put("Unlimited daily scans for VAT, WHT (1-5%), 50 Tavi & Deductions",
                "สแกนบิล VAT, หัก ณ ที่จ่าย 1-5%, 50 ทวิ และลดหย่อนได้ไม่จำกัด");
        m.put("Accountant-ready 14-column Excel (.xlsx) & Personal 0-35% calculator",
                "ส่งออก Excel 14 คอลัมน์ (ภ.พ.30/ภ.ง.ด.3-53) และคำนวณภาษี 0-35%");
        m.put("100% on-device privacy with attached document photos",
                "ประมวลผลออฟไลน์ 100% แนบรูปเอกสารไว้ในเครื่อง ปลอดภัยสูงสุด");
        m.put("Unlock Forever (%s)", "ปลดล็อกถาวร (%s)");
        m.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play...");
        m.put("Purchase completed — QTax Pro is active!", "ชำระเงินสำเร็จ — เปิดใช้งาน QTax Pro แล้ว!");
        m.put("Purchase restored — QTax Pro is active!", "กู้คืนสิทธิ์สำเร็จ — QTax Pro พร้อมใช้งาน!");
        m.put("No previous QTax Pro purchase found on this Google account", "ไม่พบประวัติการซื้อ QTax Pro ในบัญชี Google นี้");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Google Play — ตรวจสอบอินเทอร์เน็ตเมื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Camera permission is required to capture an invoice", "ต้องอนุญาตใช้กล้องก่อนถ่ายรูปเอกสารภาษี");
        m.put("Could not read invoice image", "ไม่สามารถอ่านรูปเอกสารได้");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String getLang(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx == null) return EN;
        String saved = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null);
        if (EN.equals(saved) || TH.equals(saved)) {
            cachedLang = saved;
            return saved;
        }
        cachedLang = "th".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) {
        return TH.equals(getLang(ctx));
    }

    public static void toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        cachedLang = next;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LANG, next).apply();
        }
    }

    public static String t(Context ctx, String enKey) {
        if (!isThai(ctx)) return enKey;
        String th = EN_TO_TH.get(enKey);
        return th != null ? th : enKey;
    }

    public static String tf(Context ctx, String enKey, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th") : Locale.US, t(ctx, enKey), args);
    }
}
