package com.pmdeveloper.qtax;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary with system-locale auto-detect and plain-language labels (KAIZEN-010/016).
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
        m.put("VAT Summary", "สรุปภาษี VAT");
        m.put("Vault", "แฟ้มภาษี");
        m.put("Vault (%d)", "แฟ้มภาษี (%d)");
        m.put("SME Tax Invoice & VAT Vault", "เก็บใบกำกับภาษี & สรุป VAT ออฟไลน์");
        m.put("Extract Tax ID, Invoice No., VAT 7% & WHT from tax invoices 100% offline. Export accountant-ready Excel (.xlsx).",
                "ดึงเลขผู้เสียภาษี เลขที่บิล ยอดก่อนภาษี และ VAT 7% อัตโนมัติ ออฟไลน์ 100% ส่งออก Excel (.xlsx) ส่งบัญชีได้ทันที");
        m.put("Select Tax Invoice", "เลือกรูปใบกำกับภาษี");
        m.put("Take Invoice Photo", "ถ่ายรูปใบกำกับภาษี");
        m.put("Add Manual Entry", "จดบิลภาษีเอง");
        m.put("Reading tax invoice offline...", "กำลังอ่านข้อมูลใบกำกับภาษี...");
        m.put("Latest: %s · VAT %s · Total %s", "ล่าสุด: %s · VAT %s · รวม %s");
        m.put("Monthly VAT & WHT Overview", "สรุปภาษีซื้อ-ขาย & หัก ณ ที่จ่าย");
        m.put("Input VAT (Credit)", "ภาษีซื้อ (เครดิตภาษี)");
        m.put("Output VAT (Sales)", "ภาษีขาย");
        m.put("Net VAT Payable", "ภาษีมูลค่าเพิ่มที่ต้องชำระสุทธิ");
        m.put("VAT Refund / Credit Carry", "เครดิตภาษีคงเหลือ (ขอคืนได้)");
        m.put("Total Withholding Tax (WHT)", "ภาษีหัก ณ ที่จ่ายรวม");
        m.put("Total Purchase Volume", "ยอดซื้อ/ค่าใช้จ่ายรวม");
        m.put("Input Tax Invoices", "จำนวนบิลภาษีซื้อ");
        m.put("Output Tax Invoices", "จำนวนบิลภาษีขาย");
        m.put("WHT Certificates", "เอกสารหัก ณ ที่จ่าย");
        m.put("Export Excel (.xlsx)", "ส่งออก Excel (.xlsx)");
        m.put("CSV", "CSV");
        m.put("Share", "แชร์ส่งบัญชี");
        m.put("Saved Invoices (%d)", "เอกสารในแฟ้มทั้งหมด (%d)");
        m.put("No invoices yet — scan a tax invoice or add manually", "ยังไม่มีใบกำกับภาษี — สแกนบิลหรือจดรายการแรกได้เลย");
        m.put("No entries match this filter", "ไม่พบเอกสารในหมวดนี้");
        m.put("Clear All", "ล้างทั้งหมด");
        m.put("All", "ทั้งหมด");
        m.put("Input VAT", "ภาษีซื้อ");
        m.put("Output VAT", "ภาษีขาย");
        m.put("WHT", "หัก ณ ที่จ่าย");
        m.put("Confirm Tax Invoice", "ตรวจสอบใบกำกับภาษี");
        m.put("Vendor / Company", "ชื่อบริษัท / ร้านค้า");
        m.put("Tax ID", "เลขประจำตัวผู้เสียภาษี (13 หลัก)");
        m.put("Invoice No.", "เลขที่ใบกำกับภาษี");
        m.put("Date", "วันที่");
        m.put("Doc Type", "ประเภทเอกสาร");
        m.put("Subtotal", "ยอดก่อน VAT");
        m.put("VAT 7%", "ภาษี VAT 7%");
        m.put("Grand Total", "ยอดรวมสุทธิ");
        m.put("Auto 7% VAT", "คำนวณ VAT 7% อัตโนมัติ");
        m.put("Invoice Details", "รายละเอียดใบกำกับภาษี");
        m.put("Attached Invoice Photo", "รูปใบกำกับภาษีที่แนบ");
        m.put("Tap photo to zoom", "แตะที่รูปเพื่อขยายเต็มจอ");
        m.put("No photo attached", "ไม่มีรูปแนบในรายการนี้");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Photo", "ไฟล์รูป");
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
        m.put("Offline Tax AI Engine", "สถานะระบบอ่านใบกำกับภาษีออฟไลน์");
        m.put("Preparing offline Thai/EN tax engine...", "กำลังเตรียมระบบอ่านบิลภาษีออฟไลน์...");
        m.put("Thai/EN Tax Invoice AI Ready 100%", "ระบบอ่านใบกำกับภาษีไทย-อังกฤษ พร้อมใช้งาน 100%");
        m.put("Failed to load AI model: %s", "โหลดโมเดลไม่สำเร็จ: %s");
        m.put("All tax invoices stay 100% on-device. Zero cloud uploads.", "ข้อมูลภาษีและรูปบิลอยู่บนเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์");
        m.put("Exported Excel to Downloads/%s", "ส่งออก Excel ไปที่ Downloads/%s สำเร็จ");
        m.put("Exported CSV to Downloads/%s", "ส่งออก CSV ไปที่ Downloads/%s สำเร็จ");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้ครบโควตาฟรีวันนี้ (5/5) — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("No invoices to export yet", "ยังไม่มีใบกำกับภาษีให้ส่งออก");
        m.put("Unlock QTax Pro (%s · One-Time)", "ปลดล็อก QTax Pro (%s · จ่ายครั้งเดียว)");
        m.put("Your private SME tax vault forever — unlimited invoice scans, VAT summaries & Excel export.", "แฟ้มภาษีธุรกิจส่วนตัวตลอดชีพ — สแกนไม่จำกัด พร้อมตาราง VAT 7% ส่งบัญชี");
        m.put("Unlimited daily Tax Invoice & WHT AI scans", "สแกนใบกำกับภาษีและหนังสือรับรองหัก ณ ที่จ่ายไม่จำกัดต่อวัน");
        m.put("Accountant-ready 11-column Excel (.xlsx) & CSV VAT reports", "ส่งออกตาราง Excel (.xlsx) 11 คอลัมน์ครบเลขผู้เสียภาษีและ VAT 7%");
        m.put("100% on-device privacy with attached invoice photos", "ประมวลผลออฟไลน์ 100% แนบรูปบิลในเครื่อง ปลอดภัยสูงสุด");
        m.put("Unlock Forever (%s)", "ปลดล็อกถาวร (%s)");
        m.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play...");
        m.put("Purchase completed — QTax Pro is active!", "ชำระเงินสำเร็จ — เปิดใช้งาน QTax Pro แล้ว!");
        m.put("Purchase restored — QTax Pro is active!", "กู้คืนสิทธิ์สำเร็จ — QTax Pro พร้อมใช้งาน!");
        m.put("No previous QTax Pro purchase found on this Google account", "ไม่พบประวัติการซื้อ QTax Pro ในบัญชี Google นี้");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Google Play — ตรวจสอบอินเทอร์เน็ตเมื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Camera permission is required to capture an invoice", "ต้องอนุญาตใช้กล้องก่อนถ่ายรูปใบกำกับภาษี");
        m.put("Could not read invoice image", "ไม่สามารถอ่านรูปใบกำกับภาษีได้");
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
