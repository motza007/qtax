package com.pmdeveloper.qtax;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Private on-device Personal & SME Tax Vault storing TaxRecord items, attached photos,
 * personal income profile, and exporting an accountant-ready 14-column Excel/CSV report.
 */
public final class TaxVaultStore {
    private static final String PREFS = "qtax_vault_prefs";
    private static final String KEY_RECORDS = "records_json";
    private static final String KEY_MANUAL_INCOME = "manual_annual_income";
    private static final String KEY_MERCHANT_408 = "is_merchant_408";

    private TaxVaultStore() {}

    public static double getManualAnnualIncome(Context ctx) {
        if (ctx == null) return 0.0;
        return Double.longBitsToDouble(ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_MANUAL_INCOME, Double.doubleToRawLongBits(0.0)));
    }

    public static boolean isMerchant408(Context ctx) {
        return ctx != null && ctx.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_MERCHANT_408, false);
    }

    public static void savePersonalSettings(Context ctx, double manualAnnualIncome, boolean merchant408) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_MANUAL_INCOME, Double.doubleToRawLongBits(Math.max(0.0, manualAnnualIncome)))
                .putBoolean(KEY_MERCHANT_408, merchant408)
                .apply();
    }

    public static List<TaxRecord> list(Context ctx) {
        List<TaxRecord> out = new ArrayList<>();
        if (ctx == null) return out;
        String raw = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_RECORDS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                TaxRecord r = new TaxRecord();
                r.id = o.optString("id", String.valueOf(i));
                r.docType = o.optString("docType", "INPUT_VAT");
                r.docReason = o.optString("docReason", "");
                r.vendorName = o.optString("vendor", "Vendor");
                r.taxId = o.optString("taxId", "");
                r.branchCode = o.optString("branchCode", "00000");
                r.invoiceNo = o.optString("invoiceNo", "");
                r.dateText = o.optString("date", "");
                r.taxPeriod = o.optString("taxPeriod", "");
                if (r.taxPeriod.isEmpty()) r.taxPeriod = TaxInvoiceParser.deriveTaxPeriod(r.dateText);
                r.subtotal = o.optDouble("subtotal", 0.0);
                r.vatRate = o.optDouble("vatRate", 7.0);
                r.vatAmount = o.optDouble("vatAmount", 0.0);
                r.whtRate = o.optDouble("whtRate", 0.0);
                r.whtAmount = o.optDouble("whtAmount", 0.0);
                r.whtForm = o.optString("whtForm", "PND53");
                r.deductionType = o.optString("deductionType", "OTHER_DEDUCT");
                r.grandTotal = o.optDouble("grandTotal", 0.0);
                r.detailText = TaxInvoiceParser.sanitizeStoredDetail(o.optString("detailText", ""));
                r.imagePath = o.optString("imagePath", "");
                out.add(r);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void add(Context ctx, TaxRecord r) {
        List<TaxRecord> all = list(ctx);
        all.add(0, r);
        save(ctx, all);
    }

    public static void update(Context ctx, TaxRecord updated) {
        if (ctx == null || updated == null || updated.id == null) return;
        List<TaxRecord> all = list(ctx);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (updated.id.equals(all.get(i).id)) {
                all.set(i, updated);
                found = true;
                break;
            }
        }
        if (!found) all.add(0, updated);
        save(ctx, all);
    }

    public static void deleteById(Context ctx, String id) {
        List<TaxRecord> all = list(ctx);
        for (TaxRecord r : all) {
            if (id != null && id.equals(r.id)) deleteImageQuietly(r.imagePath);
        }
        all.removeIf(x -> id != null && id.equals(x.id));
        save(ctx, all);
    }

    public static void clear(Context ctx) {
        List<TaxRecord> all = list(ctx);
        for (TaxRecord r : all) deleteImageQuietly(r.imagePath);
        save(ctx, new ArrayList<>());
    }

    public static String saveInvoiceImage(Context ctx, File srcFile, String recordId) {
        if (ctx == null || srcFile == null || !srcFile.exists()) return "";
        String safeId = (recordId != null && !recordId.trim().isEmpty())
                ? recordId.trim().replaceAll("[^A-Za-z0-9_-]", "")
                : String.valueOf(System.currentTimeMillis());
        File invDir = new File(ctx.getApplicationContext().getFilesDir(), "invoices");
        if (!invDir.exists()) invDir.mkdirs();
        File dst = new File(invDir, "inv_" + safeId + ".jpg");

        Bitmap bmp = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(srcFile.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return "";
            int sample = 1;
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxDim / sample > 1440) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(srcFile.getAbsolutePath(), opts);
            if (bmp == null) return "";
            int rot = readExifRotation(srcFile.getAbsolutePath());
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                if (rotated != bmp) { bmp.recycle(); bmp = rotated; }
            }
            if (Math.max(bmp.getWidth(), bmp.getHeight()) > 1440) {
                float scale = 1440f / Math.max(bmp.getWidth(), bmp.getHeight());
                Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * scale)),
                        Math.max(1, Math.round(bmp.getHeight() * scale)), true);
                if (scaled != bmp) { bmp.recycle(); bmp = scaled; }
            }
            try (FileOutputStream fos = new FileOutputStream(dst)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos);
                fos.flush();
            }
            return dst.getAbsolutePath();
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    private static int readExifRotation(String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (Throwable ignored) {}
        return 0;
    }

    private static void deleteImageQuietly(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        try {
            File f = new File(imagePath);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}
    }

    public static List<TaxRecord> filterByPeriod(List<TaxRecord> items, String period) {
        if (period == null || period.isEmpty() || "ALL".equals(period)) return items;
        List<TaxRecord> out = new ArrayList<>();
        for (TaxRecord r : items) if (period.equals(r.taxPeriod)) out.add(r);
        return out;
    }

    public static List<String> listTaxPeriods(List<TaxRecord> items) {
        Set<String> set = new LinkedHashSet<>();
        set.add("ALL");
        for (TaxRecord r : items) {
            if (r.taxPeriod != null && !r.taxPeriod.isEmpty()) set.add(r.taxPeriod);
        }
        return new ArrayList<>(set);
    }

    public static double totalInputVat(List<TaxRecord> items) {
        double s = 0;
        for (TaxRecord r : items) if ("INPUT_VAT".equals(r.docType)) s += r.vatAmount;
        return s;
    }

    public static double totalOutputVat(List<TaxRecord> items) {
        double s = 0;
        for (TaxRecord r : items) if ("OUTPUT_VAT".equals(r.docType)) s += r.vatAmount;
        return s;
    }

    public static double totalWhtByForm(List<TaxRecord> items, String form) {
        double s = 0;
        for (TaxRecord r : items) {
            if ("WHT".equals(r.docType) && (form == null || form.equals(r.whtForm))) {
                s += r.whtAmount;
            }
        }
        return s;
    }

    public static double totalNonVatExpense(List<TaxRecord> items) {
        double s = 0;
        for (TaxRecord r : items) if ("NON_VAT_EXPENSE".equals(r.docType)) s += r.grandTotal;
        return s;
    }

    public static String docTypeLabelKey(TaxRecord r) {
        if (r == null) return "Input VAT";
        switch (r.docType != null ? r.docType : "") {
            case "OUTPUT_VAT": return "Output VAT";
            case "WHT": return "WHT";
            case "NON_VAT_EXPENSE": return "Non-VAT Expense";
            case "TAVI_50": return "50 Tavi";
            case "DEDUCTION": return "Deduction";
            default: return "Input VAT";
        }
    }

    public static String deductionLabelKey(String dt) {
        if (dt == null) return "Other Deduction";
        switch (dt) {
            case "INSURANCE": return "Insurance";
            case "HOME_LOAN": return "Home Loan Interest";
            case "FUND_SSO": return "RMF / ThaiESG / SSO";
            case "DONATION_2X": return "Donation (2x)";
            case "E_RECEIPT": return "Easy E-Receipt";
            default: return "Other Deduction";
        }
    }

    public static String taxFormName(TaxRecord r) {
        if (r == null) return "PP.30";
        switch (r.docType != null ? r.docType : "") {
            case "INPUT_VAT":
            case "OUTPUT_VAT": return "PP.30";
            case "WHT": return "PND3".equals(r.whtForm) ? "PND.3" : "PND.53";
            case "TAVI_50":
            case "DEDUCTION": return "PND.90/91";
            default: return "Expense";
        }
    }

    public static TableGrid toTableGrid(Context ctx, List<TaxRecord> items) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(java.util.Arrays.asList(
                AppLang.t(ctx, "Date"),
                AppLang.t(ctx, "Tax Period"),
                AppLang.t(ctx, "Tax Form"),
                AppLang.t(ctx, "Doc Type"),
                AppLang.t(ctx, "Vendor / Company"),
                AppLang.t(ctx, "Tax ID"),
                AppLang.t(ctx, "Branch"),
                AppLang.t(ctx, "Invoice No."),
                AppLang.t(ctx, "Subtotal"),
                AppLang.t(ctx, "VAT 7%"),
                AppLang.t(ctx, "WHT Rate"),
                AppLang.t(ctx, "WHT"),
                AppLang.t(ctx, "Grand Total"),
                AppLang.t(ctx, "Invoice Details")
        ));
        for (TaxRecord r : items) {
            String detailOneLine = r.detailText != null ? r.detailText.replace('\n', ' ').trim() : "";
            String docStr = AppLang.t(ctx, docTypeLabelKey(r));
            if ("DEDUCTION".equals(r.docType)) {
                docStr += " (" + AppLang.t(ctx, deductionLabelKey(r.deductionType)) + ")";
            }
            rows.add(java.util.Arrays.asList(
                    r.dateText,
                    r.taxPeriod != null ? r.taxPeriod : "",
                    taxFormName(r),
                    docStr,
                    r.vendorName,
                    r.taxId != null ? r.taxId : "",
                    r.branchCode != null ? r.branchCode : "00000",
                    r.invoiceNo != null ? r.invoiceNo : "",
                    String.format(Locale.US, "%.2f", r.subtotal),
                    String.format(Locale.US, "%.2f", r.vatAmount),
                    r.whtRate > 0 ? String.format(Locale.US, "%.0f%%", r.whtRate) : "0%",
                    String.format(Locale.US, "%.2f", r.whtAmount),
                    String.format(Locale.US, "%.2f", r.grandTotal),
                    detailOneLine
            ));
        }
        return new TableGrid("qtax-vault", "QTax_Report", true, System.currentTimeMillis(), rows);
    }

    private static void save(Context ctx, List<TaxRecord> items) {
        if (ctx == null) return;
        JSONArray arr = new JSONArray();
        try {
            for (TaxRecord r : items) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("docType", r.docType);
                o.put("docReason", r.docReason != null ? r.docReason : "");
                o.put("vendor", r.vendorName);
                o.put("taxId", r.taxId != null ? r.taxId : "");
                o.put("branchCode", r.branchCode != null ? r.branchCode : "00000");
                o.put("invoiceNo", r.invoiceNo != null ? r.invoiceNo : "");
                o.put("date", r.dateText);
                o.put("taxPeriod", r.taxPeriod != null ? r.taxPeriod : "");
                o.put("subtotal", r.subtotal);
                o.put("vatRate", r.vatRate);
                o.put("vatAmount", r.vatAmount);
                o.put("whtRate", r.whtRate);
                o.put("whtAmount", r.whtAmount);
                o.put("whtForm", r.whtForm != null ? r.whtForm : "PND53");
                o.put("deductionType", r.deductionType != null ? r.deductionType : "OTHER_DEDUCT");
                o.put("grandTotal", r.grandTotal);
                o.put("detailText", r.detailText != null ? r.detailText : "");
                o.put("imagePath", r.imagePath != null ? r.imagePath : "");
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_RECORDS, arr.toString()).apply();
    }
}
