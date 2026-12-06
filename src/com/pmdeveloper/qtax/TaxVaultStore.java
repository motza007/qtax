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
import java.util.List;
import java.util.Locale;

/**
 * Private on-device VAT / Invoice vault storing TaxRecord items, attached photos, and exporting 11-column Excel/CSV.
 */
public final class TaxVaultStore {
    private static final String PREFS = "qtax_vault_prefs";
    private static final String KEY_RECORDS = "records_json";

    private TaxVaultStore() {}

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
                r.invoiceNo = o.optString("invoiceNo", "");
                r.dateText = o.optString("date", "");
                r.subtotal = o.optDouble("subtotal", 0.0);
                r.vatRate = o.optDouble("vatRate", 7.0);
                r.vatAmount = o.optDouble("vatAmount", 0.0);
                r.whtAmount = o.optDouble("whtAmount", 0.0);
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

    public static double netVatPayable(List<TaxRecord> items) {
        return totalOutputVat(items) - totalInputVat(items);
    }

    public static double totalWht(List<TaxRecord> items) {
        double s = 0;
        for (TaxRecord r : items) s += r.whtAmount;
        return s;
    }

    public static double totalExpenseBase(List<TaxRecord> items) {
        double s = 0;
        for (TaxRecord r : items) if (!"OUTPUT_VAT".equals(r.docType)) s += r.grandTotal;
        return s;
    }

    public static String docTypeLabelKey(TaxRecord r) {
        if (r == null) return "Input VAT";
        if ("OUTPUT_VAT".equals(r.docType)) return "Output VAT";
        if ("WHT".equals(r.docType)) return "WHT";
        return "Input VAT";
    }

    public static TableGrid toTableGrid(Context ctx, List<TaxRecord> items) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(java.util.Arrays.asList(
                AppLang.t(ctx, "Date"),
                AppLang.t(ctx, "Doc Type"),
                AppLang.t(ctx, "Vendor / Company"),
                AppLang.t(ctx, "Tax ID"),
                AppLang.t(ctx, "Invoice No."),
                AppLang.t(ctx, "Subtotal"),
                AppLang.t(ctx, "VAT 7%"),
                AppLang.t(ctx, "WHT"),
                AppLang.t(ctx, "Grand Total"),
                AppLang.t(ctx, "Invoice Details"),
                AppLang.t(ctx, "Photo")
        ));
        for (TaxRecord r : items) {
            String detailOneLine = r.detailText != null ? r.detailText.replace('\n', ' ').trim() : "";
            String photoName = (r.imagePath != null && !r.imagePath.isEmpty()) ? new File(r.imagePath).getName() : "";
            rows.add(java.util.Arrays.asList(
                    r.dateText,
                    AppLang.t(ctx, docTypeLabelKey(r)),
                    r.vendorName,
                    r.taxId != null ? r.taxId : "",
                    r.invoiceNo != null ? r.invoiceNo : "",
                    String.format(Locale.US, "%.2f", r.subtotal),
                    String.format(Locale.US, "%.2f", r.vatAmount),
                    String.format(Locale.US, "%.2f", r.whtAmount),
                    String.format(Locale.US, "%.2f", r.grandTotal),
                    detailOneLine,
                    photoName
            ));
        }
        return new TableGrid("qtax-vault", "QTax_VAT_Report", true, System.currentTimeMillis(), rows);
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
                o.put("invoiceNo", r.invoiceNo != null ? r.invoiceNo : "");
                o.put("date", r.dateText);
                o.put("subtotal", r.subtotal);
                o.put("vatRate", r.vatRate);
                o.put("vatAmount", r.vatAmount);
                o.put("whtAmount", r.whtAmount);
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
