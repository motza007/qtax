package com.pmdeveloper.qtax;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QTax MainActivity — Executive SME Ceramic Light / Carbon Dark + Executive Teal (#0F766E).
 * Reuses QTensor OpenThai 2.2 Text OCR + OpenThai NLP Lite + OcrExcelExporter (.xlsx) from Central Tech Vault.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qtax_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final int REQ_PICK_IMAGE = 301;
    private static final int REQ_CAMERA = 302;
    private static final int REQ_CAMERA_PERM = 303;

    private static final int TAB_SCAN = 0;
    private static final int TAB_SUMMARY = 1;
    private static final int TAB_VAULT = 2;

    private enum EngineState { LOADING, READY, ERROR }

    private boolean lightTheme = true;
    private int currentTab = TAB_SCAN;
    private int vaultFilter = 0; // 0=All, 1=INPUT_VAT, 2=OUTPUT_VAT, 3=WHT
    private boolean scanning = false;
    private boolean nlpReady = false;
    private EngineState engineState = EngineState.LOADING;
    private String engineError = "";

    private long nativeHandle = 0L;
    private QTaxModelManager modelManager;
    private ProEntitlementManager proManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Uri pendingCameraUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightTheme = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_LIGHT, true);
        modelManager = new QTaxModelManager(this);
        proManager = new ProEntitlementManager(this, this);

        applySystemBars();
        rebuildUi();
        initEngineAsync();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) processInvoiceUri(uri);
        }
    }

    private void initEngineAsync() {
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
            } catch (Throwable t) {
                engineState = EngineState.ERROR;
                engineError = t.getMessage() != null ? t.getMessage() : "init error";
            }
        });
    }

    private void ensureEngineLoaded() throws Exception {
        if (nativeHandle != 0L) return;
        File textModel = modelManager.ensureTextModel();
        File nlpModel = modelManager.ensureNlpModel();
        long h = QTensorOcrNative.nativeCreate(4);
        if (h == 0L) throw new IllegalStateException("nativeCreate failed");
        int rc = QTensorOcrNative.nativeLoadText(h, textModel.getAbsolutePath());
        if (rc != 0) throw new IllegalStateException("nativeLoadText rc=" + rc);
        QTensorOcrNative.nativeSetQualityMode(h, false);
        int rcNlp = QTensorOcrNative.nativeLoadNlp(h, nlpModel.getAbsolutePath());
        nlpReady = (rcNlp == 0);
        android.util.Log.i("QTaxAI", "nativeLoadText rc=" + rc + " nativeLoadNlp rc=" + rcNlp);
        nativeHandle = h;
        engineState = EngineState.READY;
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(lightTheme ? Color.parseColor("#F5F5F7") : Color.parseColor("#09090B"));
        w.setNavigationBarColor(lightTheme ? Color.parseColor("#F5F5F7") : Color.parseColor("#09090B"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View dec = w.getDecorView();
            int flags = dec.getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            dec.setSystemUiVisibility(flags);
        }
    }

    private String t(String key) { return AppLang.t(this, key); }
    private String tf(String key, Object... args) { return AppLang.tf(this, key, args); }
    private int dp(int v) { return LiquidGlass.dp(this, v); }

    private void rebuildUi() {
        applySystemBars();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(LiquidGlass.canvasBackdrop(lightTheme));
        root.setPadding(dp(16), dp(12), dp(16), dp(14));
        root.setFitsSystemWindows(true);

        root.addView(buildHeader());
        root.addView(spaceV(10));
        root.addView(buildTabs());
        root.addView(spaceV(10));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (currentTab == TAB_SCAN) buildScanTab(content);
        else if (currentTab == TAB_SUMMARY) buildSummaryTab(content);
        else buildVaultTab(content);

        root.addView(content);
        setContentView(root);
    }

    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(LiquidGlass.iconBadge(this, 12, lightTheme, LiquidGlass.accent(lightTheme)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_shield);
        iv.setColorFilter(LiquidGlass.accent(lightTheme));
        badge.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        row.addView(badge);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        titles.setLayoutParams(tlp);
        TextView title = new TextView(this);
        title.setText("QTax");
        title.setTextSize(19f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        titles.addView(title);

        boolean pro = ProEntitlementManager.isPro(this);
        TextView sub = new TextView(this);
        sub.setText(pro ? t("Pro Active · 100% Offline")
                : tf("Free today %d/5 · 100%% Offline", DailyQuotaManager.getRemaining(this, false)));
        sub.setTextSize(12.5f);
        sub.setTextColor(LiquidGlass.textMuted(lightTheme));
        titles.addView(sub);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        menuBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        menuBtn.setClickable(true);
        ImageView menuIv = new ImageView(this);
        menuIv.setImageResource(R.drawable.ic_menu);
        menuIv.setColorFilter(LiquidGlass.textPrimary(lightTheme));
        menuBtn.addView(menuIv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn);
        return row;
    }

    private View buildTabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        int count = TaxVaultStore.list(this).size();
        bar.addView(tabBtn(TAB_SCAN, R.drawable.ic_camera, t("Scan")));
        bar.addView(tabBtn(TAB_SUMMARY, R.drawable.ic_shield, t("VAT Summary")));
        bar.addView(tabBtn(TAB_VAULT, R.drawable.ic_history, count > 0 ? tf("Vault (%d)", count) : t("Vault")));
        return bar;
    }

    private View tabBtn(int idx, int iconRes, String label) {
        boolean sel = (currentTab == idx);
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setGravity(Gravity.CENTER);
        tab.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
        tab.setClickable(true);
        if (sel) tab.setBackground(LiquidGlass.surface(this, 10, lightTheme, 0, true));
        int col = sel ? LiquidGlass.accent(lightTheme) : LiquidGlass.textMuted(lightTheme);
        tab.addView(LiquidGlass.vectorIcon(this, iconRes, 17, col));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(sel ? LiquidGlass.textPrimary(lightTheme) : LiquidGlass.textMuted(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        tab.addView(tv, lp);
        tab.setOnClickListener(v -> {
            if (currentTab != idx) { currentTab = idx; rebuildUi(); }
        });
        return tab;
    }

    private void buildScanTab(LinearLayout parent) {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        hero.setPadding(dp(18), dp(20), dp(18), dp(18));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout b = new FrameLayout(this);
        b.setBackground(LiquidGlass.iconBadge(this, 12, lightTheme, LiquidGlass.accent(lightTheme)));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_shield);
        iv.setColorFilter(LiquidGlass.accent(lightTheme));
        b.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        hdr.addView(b);

        TextView ht = new TextView(this);
        ht.setText(t("SME Tax Invoice & VAT Vault"));
        ht.setTextSize(17.5f);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        ht.setTextColor(LiquidGlass.textPrimary(lightTheme));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        hdr.addView(ht, tlp);
        hero.addView(hdr);

        hero.addView(spaceV(10));
        TextView desc = new TextView(this);
        desc.setText(scanning ? t("Reading tax invoice offline...")
                : t("Extract Tax ID, Invoice No., VAT 7% & WHT from tax invoices 100% offline. Export accountant-ready Excel (.xlsx)."));
        desc.setTextSize(13.5f);
        desc.setLineSpacing(dp(3), 1f);
        desc.setTextColor(LiquidGlass.textMuted(lightTheme));
        hero.addView(desc);

        hero.addView(spaceV(16));
        hero.addView(actionButton(R.drawable.ic_photo, t("Select Tax Invoice"), true, v -> openGalleryPicker()));
        hero.addView(spaceV(10));
        hero.addView(actionButton(R.drawable.ic_camera, t("Take Invoice Photo"), false, v -> openCameraCapture()));
        hero.addView(spaceV(10));
        hero.addView(actionButton(R.drawable.ic_text, t("Add Manual Entry"), false, v -> showEditTaxDialog(TaxInvoiceParser.parse(""), false)));
        parent.addView(hero);

        List<TaxRecord> items = TaxVaultStore.list(this);
        if (!items.isEmpty()) {
            parent.addView(spaceV(12));
            TaxRecord top = items.get(0);
            LinearLayout rec = new LinearLayout(this);
            rec.setOrientation(LinearLayout.HORIZONTAL);
            rec.setGravity(Gravity.CENTER_VERTICAL);
            rec.setMinimumHeight(dp(56));
            rec.setBackground(LiquidGlass.surface(this, 16, lightTheme, 0, true));
            rec.setPadding(dp(14), dp(12), dp(14), dp(12));
            TextView tv = new TextView(this);
            tv.setText(tf("Latest: %s · VAT %s · Total %s",
                    top.vendorName, formatMoney(top.vatAmount), formatMoney(top.grandTotal)));
            tv.setTextSize(13.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(LiquidGlass.textPrimary(lightTheme));
            rec.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            rec.setOnClickListener(v -> { currentTab = TAB_VAULT; rebuildUi(); });
            parent.addView(rec);
        }
    }

    private void buildSummaryTab(LinearLayout parent) {
        List<TaxRecord> items = TaxVaultStore.list(this);
        double inVat = TaxVaultStore.totalInputVat(items);
        double outVat = TaxVaultStore.totalOutputVat(items);
        double netVat = outVat - inVat;
        double wht = TaxVaultStore.totalWht(items);
        double vol = TaxVaultStore.totalExpenseBase(items);

        int cIn = 0, cOut = 0, cWht = 0;
        for (TaxRecord r : items) {
            if ("OUTPUT_VAT".equals(r.docType)) cOut++;
            else if ("WHT".equals(r.docType)) cWht++;
            else cIn++;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView head = new TextView(this);
        head.setText(t("Monthly VAT & WHT Overview"));
        head.setTextSize(16.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(LiquidGlass.textPrimary(lightTheme));
        card.addView(head);
        card.addView(spaceV(12));

        LinearLayout kpis = new LinearLayout(this);
        kpis.setOrientation(LinearLayout.HORIZONTAL);
        kpis.addView(kpiBox(t("Input VAT (Credit)"), formatMoney(inVat), LiquidGlass.VAT_GREEN));
        kpis.addView(spaceH(10));
        kpis.addView(kpiBox(t("Output VAT (Sales)"), formatMoney(outVat), LiquidGlass.TAX_AMBER));
        card.addView(kpis);
        card.addView(spaceV(10));

        LinearLayout netBox = new LinearLayout(this);
        netBox.setOrientation(LinearLayout.HORIZONTAL);
        netBox.setGravity(Gravity.CENTER_VERTICAL);
        netBox.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        netBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView nt = new TextView(this);
        nt.setText(netVat >= 0 ? t("Net VAT Payable") : t("VAT Refund / Credit Carry"));
        nt.setTextSize(13.5f);
        nt.setTextColor(LiquidGlass.textMuted(lightTheme));
        netBox.addView(nt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nv = new TextView(this);
        nv.setText(formatMoney(Math.abs(netVat)));
        nv.setTextSize(15.5f);
        nv.setTypeface(Typeface.DEFAULT_BOLD);
        nv.setTextColor(netVat > 0 ? LiquidGlass.DUE_RED : LiquidGlass.VAT_GREEN);
        netBox.addView(nv);
        card.addView(netBox);
        card.addView(spaceV(12));

        LinearLayout statsBox = new LinearLayout(this);
        statsBox.setOrientation(LinearLayout.VERTICAL);
        statsBox.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        statsBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        statsBox.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        statsBox.addView(statRow(t("Total Withholding Tax (WHT)"), formatMoney(wht)));
        statsBox.addView(statRow(t("Total Purchase Volume"), formatMoney(vol)));
        statsBox.addView(statRow(t("Input Tax Invoices"), String.valueOf(cIn)));
        statsBox.addView(statRow(t("Output Tax Invoices"), String.valueOf(cOut)));
        statsBox.addView(statRow(t("WHT Certificates"), String.valueOf(cWht)));
        card.addView(statsBox);
        card.addView(spaceV(12));

        LinearLayout exRow = new LinearLayout(this);
        exRow.setOrientation(LinearLayout.HORIZONTAL);
        exRow.addView(compactActionBtn(R.drawable.ic_save, t("Export Excel (.xlsx)"), true, v -> exportVault(false, false)),
                new LinearLayout.LayoutParams(0, dp(48), 1.8f));
        exRow.addView(spaceH(8));
        exRow.addView(compactActionBtn(R.drawable.ic_text, t("CSV"), false, v -> exportVault(true, false)),
                new LinearLayout.LayoutParams(0, dp(48), 0.9f));
        exRow.addView(spaceH(8));
        exRow.addView(compactActionBtn(R.drawable.ic_share, t("Share"), false, v -> exportVault(false, true)),
                new LinearLayout.LayoutParams(0, dp(48), 1f));
        card.addView(exRow);

        parent.addView(card);
    }

    private View statRow(String label, String val) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(5), 0, dp(5));
        TextView lt = new TextView(this);
        lt.setText(label);
        lt.setTextSize(13f);
        lt.setTextColor(LiquidGlass.textMuted(lightTheme));
        r.addView(lt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView vt = new TextView(this);
        vt.setText(val);
        vt.setTextSize(13.5f);
        vt.setTypeface(Typeface.DEFAULT_BOLD);
        vt.setTextColor(LiquidGlass.textPrimary(lightTheme));
        r.addView(vt);
        return r;
    }

    private View kpiBox(String label, String val, int col) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lt = new TextView(this);
        lt.setText(label);
        lt.setTextSize(12f);
        lt.setTextColor(LiquidGlass.textMuted(lightTheme));
        b.addView(lt);
        TextView vt = new TextView(this);
        vt.setText(val);
        vt.setTextSize(17f);
        vt.setTypeface(Typeface.DEFAULT_BOLD);
        vt.setTextColor(col);
        vt.setPadding(0, dp(4), 0, 0);
        b.addView(vt);
        return b;
    }

    private void buildVaultTab(LinearLayout parent) {
        List<TaxRecord> items = TaxVaultStore.list(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout b = new FrameLayout(this);
        b.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, LiquidGlass.accent(lightTheme)));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        ImageView hiv = new ImageView(this);
        hiv.setImageResource(R.drawable.ic_history);
        hiv.setColorFilter(LiquidGlass.accent(lightTheme));
        b.addView(hiv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        hdr.addView(b);

        TextView ht = new TextView(this);
        ht.setText(tf("Saved Invoices (%d)", items.size()));
        ht.setTextSize(15.5f);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        ht.setTextColor(LiquidGlass.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(10);
        hdr.addView(ht, lp);

        if (!items.isEmpty()) {
            TextView clr = new TextView(this);
            clr.setText(t("Clear All"));
            clr.setTextSize(12.5f);
            clr.setTextColor(LiquidGlass.accent(lightTheme));
            clr.setPadding(dp(10), dp(8), dp(10), dp(8));
            clr.setOnClickListener(v -> { TaxVaultStore.clear(this); rebuildUi(); });
            hdr.addView(clr);
        }
        card.addView(hdr);
        card.addView(spaceV(8));

        LinearLayout filterBar = new LinearLayout(this);
        filterBar.setOrientation(LinearLayout.HORIZONTAL);
        String[] fltLabels = { t("All"), t("Input VAT"), t("Output VAT"), t("WHT") };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            if (i > 0) filterBar.addView(spaceH(5));
            TextView chip = chipToggle(fltLabels[i], vaultFilter == i, v -> {
                if (vaultFilter != idx) {
                    vaultFilter = idx;
                    rebuildUi();
                }
            });
            chip.setTextSize(11.5f);
            filterBar.addView(chip, new LinearLayout.LayoutParams(0, dp(36), 1f));
        }
        card.addView(filterBar);
        card.addView(spaceV(10));

        List<TaxRecord> visible = new ArrayList<>();
        for (TaxRecord r : items) {
            if (vaultFilter == 1 && !"INPUT_VAT".equals(r.docType)) continue;
            if (vaultFilter == 2 && !"OUTPUT_VAT".equals(r.docType)) continue;
            if (vaultFilter == 3 && !"WHT".equals(r.docType)) continue;
            visible.add(r);
        }

        if (items.isEmpty()) {
            TextView em = new TextView(this);
            em.setText(t("No invoices yet — scan a tax invoice or add manually"));
            em.setTextSize(13.5f);
            em.setTextColor(LiquidGlass.textMuted(lightTheme));
            em.setGravity(Gravity.CENTER);
            em.setPadding(dp(16), dp(32), dp(16), dp(32));
            card.addView(em);
        } else if (visible.isEmpty()) {
            TextView em = new TextView(this);
            em.setText(t("No entries match this filter"));
            em.setTextSize(13.5f);
            em.setTextColor(LiquidGlass.textMuted(lightTheme));
            em.setGravity(Gravity.CENTER);
            em.setPadding(dp(16), dp(32), dp(16), dp(32));
            card.addView(em);
        } else {
            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (TaxRecord r : visible) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(66));
                row.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
                row.setPadding(dp(10), dp(10), dp(12), dp(10));
                row.setClickable(true);

                int badgeCol = docTypeColor(r.docType);
                FrameLayout thumbFrame = new FrameLayout(this);
                thumbFrame.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, badgeCol));
                thumbFrame.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(54)));
                Bitmap thumbBmp = decodeSampledBitmap(r.imagePath, dp(88), dp(108));
                if (thumbBmp != null) {
                    ImageView tiv = new ImageView(this);
                    tiv.setImageBitmap(thumbBmp);
                    tiv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    tiv.setClipToOutline(true);
                    GradientDrawable clip = new GradientDrawable();
                    clip.setCornerRadius(dp(8));
                    clip.setColor(Color.WHITE);
                    tiv.setBackground(clip);
                    thumbFrame.addView(tiv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                } else {
                    ImageView ph = new ImageView(this);
                    ph.setImageResource(R.drawable.ic_photo);
                    ph.setColorFilter(badgeCol);
                    thumbFrame.addView(ph, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
                }
                row.addView(thumbFrame);
                row.addView(spaceH(10));

                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView m = new TextView(this);
                m.setText(r.vendorName);
                m.setTextSize(14f);
                m.setSingleLine(true);
                m.setEllipsize(TextUtils.TruncateAt.END);
                m.setTypeface(Typeface.DEFAULT_BOLD);
                m.setTextColor(LiquidGlass.textPrimary(lightTheme));
                col.addView(m);

                String meta = t(TaxVaultStore.docTypeLabelKey(r)) + " · " + r.dateText;
                if (r.taxId != null && !r.taxId.isEmpty()) meta += " · ID " + r.taxId;
                TextView sub = new TextView(this);
                sub.setText(meta);
                sub.setTextSize(11.5f);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                sub.setTextColor(badgeCol);
                col.addView(sub);

                if (r.invoiceNo != null && !r.invoiceNo.isEmpty()) {
                    TextView inv = new TextView(this);
                    inv.setText(t("Invoice No.") + ": " + r.invoiceNo + " · VAT " + formatMoney(r.vatAmount));
                    inv.setTextSize(11f);
                    inv.setSingleLine(true);
                    inv.setEllipsize(TextUtils.TruncateAt.END);
                    inv.setTextColor(LiquidGlass.textMuted(lightTheme));
                    col.addView(inv);
                }
                row.addView(col);

                LinearLayout rightCol = new LinearLayout(this);
                rightCol.setOrientation(LinearLayout.VERTICAL);
                rightCol.setGravity(Gravity.END);
                rightCol.setPadding(dp(8), 0, dp(2), 0);
                TextView amt = new TextView(this);
                amt.setText(formatMoney(r.grandTotal));
                amt.setTextSize(14.5f);
                amt.setTypeface(Typeface.DEFAULT_BOLD);
                amt.setTextColor(LiquidGlass.textPrimary(lightTheme));
                rightCol.addView(amt);
                TextView vatSub = new TextView(this);
                vatSub.setText("VAT " + formatMoney(r.vatAmount));
                vatSub.setTextSize(11f);
                vatSub.setTypeface(Typeface.DEFAULT_BOLD);
                vatSub.setTextColor(badgeCol);
                rightCol.addView(vatSub);
                row.addView(rightCol);

                row.setOnClickListener(v -> showTaxDetailDialog(r));
                row.setOnLongClickListener(v -> {
                    TaxVaultStore.deleteById(this, r.id);
                    rebuildUi();
                    return true;
                });
                list.addView(row);
                list.addView(spaceV(8));
            }
            sv.addView(list);
            card.addView(sv);
        }
        parent.addView(card);
    }

    private int docTypeColor(String docType) {
        if ("OUTPUT_VAT".equals(docType)) return LiquidGlass.TAX_AMBER;
        if ("WHT".equals(docType)) return LiquidGlass.DUE_RED;
        return LiquidGlass.VAT_GREEN;
    }

    private Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int sample = 1;
            while ((opts.outWidth / sample) > reqW * 2 && (opts.outHeight / sample) > reqH * 2) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, dec);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void showTaxDetailDialog(TaxRecord rec) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(LiquidGlass.surface(this, 20, lightTheme, 0, false));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(rec.vendorName);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        topRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView amtTv = new TextView(this);
        amtTv.setText(formatMoney(rec.grandTotal));
        amtTv.setTextSize(17.5f);
        amtTv.setTypeface(Typeface.DEFAULT_BOLD);
        amtTv.setTextColor(LiquidGlass.accent(lightTheme));
        topRow.addView(amtTv);
        box.addView(topRow);
        box.addView(spaceV(6));

        int typeCol = docTypeColor(rec.docType);
        TextView badge = new TextView(this);
        badge.setText(t(TaxVaultStore.docTypeLabelKey(rec)) + " · " + rec.dateText
                + (rec.taxId != null && !rec.taxId.isEmpty() ? " · Tax ID " + rec.taxId : ""));
        badge.setTextSize(12.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(typeCol);
        badge.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, typeCol));
        badge.setPadding(dp(10), dp(6), dp(10), dp(6));
        box.addView(badge);
        box.addView(spaceV(8));

        LinearLayout taxGrid = new LinearLayout(this);
        taxGrid.setOrientation(LinearLayout.VERTICAL);
        taxGrid.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        taxGrid.setPadding(dp(12), dp(8), dp(12), dp(8));
        if (rec.invoiceNo != null && !rec.invoiceNo.isEmpty()) {
            taxGrid.addView(statRow(t("Invoice No."), rec.invoiceNo));
        }
        taxGrid.addView(statRow(t("Subtotal"), formatMoney(rec.subtotal)));
        taxGrid.addView(statRow(t("VAT 7%"), formatMoney(rec.vatAmount)));
        if (rec.whtAmount > 0.0) {
            taxGrid.addView(statRow(t("WHT"), formatMoney(rec.whtAmount)));
        }
        box.addView(taxGrid);

        Bitmap previewBmp = decodeSampledBitmap(rec.imagePath, 900, 900);
        if (previewBmp != null) {
            box.addView(spaceV(10));
            TextView imgLbl = new TextView(this);
            imgLbl.setText(t("Attached Invoice Photo") + " (" + t("Tap photo to zoom") + ")");
            imgLbl.setTextSize(12f);
            imgLbl.setTypeface(Typeface.DEFAULT_BOLD);
            imgLbl.setTextColor(LiquidGlass.textMuted(lightTheme));
            box.addView(imgLbl);
            box.addView(spaceV(6));

            ImageView iv = new ImageView(this);
            iv.setImageBitmap(previewBmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setMaxHeight(dp(140));
            iv.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
            iv.setPadding(dp(4), dp(4), dp(4), dp(4));
            iv.setOnClickListener(v -> showFullPhotoDialog(rec.imagePath));
            box.addView(iv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        box.addView(spaceV(10));
        TextView detLbl = new TextView(this);
        detLbl.setText(t("Invoice Details"));
        detLbl.setTextSize(12.5f);
        detLbl.setTypeface(Typeface.DEFAULT_BOLD);
        detLbl.setTextColor(LiquidGlass.textPrimary(lightTheme));
        box.addView(detLbl);
        box.addView(spaceV(6));

        TextView detTv = new TextView(this);
        String cleanBody = TaxInvoiceParser.sanitizeStoredDetail(rec.detailText);
        if (cleanBody.isEmpty()) cleanBody = rec.vendorName + " · " + formatMoney(rec.grandTotal);
        detTv.setText(cleanBody);
        detTv.setTextSize(14f);
        detTv.setLineSpacing(dp(4), 1f);
        detTv.setTextColor(LiquidGlass.textPrimary(lightTheme));
        detTv.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        detTv.setPadding(dp(12), dp(10), dp(12), dp(10));
        detTv.setTextIsSelectable(true);
        box.addView(detTv);

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(12));

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.addView(compactActionBtn(R.drawable.ic_text, t("Edit"), true, v -> {
            dlg.dismiss();
            showEditTaxDialog(rec, true);
        }), new LinearLayout.LayoutParams(0, dp(46), 1.2f));
        btns.addView(spaceH(8));
        btns.addView(compactActionBtn(R.drawable.ic_close, t("Delete"), false, v -> {
            TaxVaultStore.deleteById(this, rec.id);
            dlg.dismiss();
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        btns.addView(spaceH(8));
        btns.addView(compactActionBtn(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 0.9f));
        outer.addView(btns);

        dlg.setContentView(outer);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(dp(400), getResources().getDisplayMetrics().widthPixels - dp(24));
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.86f);
            dlg.getWindow().setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(maxH - dp(80), dp(620))));
        }
        dlg.show();
    }

    private void showFullPhotoDialog(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Bitmap bmp = decodeSampledBitmap(imagePath, 1440, 1440);
        if (bmp == null) {
            Toast.makeText(this, t("No photo attached"), Toast.LENGTH_SHORT).show();
            return;
        }
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#09090B"));
        root.setPadding(dp(12), dp(14), dp(12), dp(14));

        final boolean[] zoomed = { false };
        FrameLayout canvas = new FrameLayout(this);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable renderPhoto = () -> {
            canvas.removeAllViews();
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            if (!zoomed[0]) {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                canvas.addView(iv, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                ScrollView vScroll = new ScrollView(this);
                HorizontalScrollView hScroll = new HorizontalScrollView(this);
                int targetW = Math.max(bmp.getWidth(), getResources().getDisplayMetrics().widthPixels * 2);
                int targetH = Math.round((float) targetW * bmp.getHeight() / Math.max(1, bmp.getWidth()));
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                hScroll.addView(iv, new ViewGroup.LayoutParams(targetW, targetH));
                vScroll.addView(hScroll);
                canvas.addView(vScroll, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        };
        renderPhoto.run();
        root.addView(canvas);
        root.addView(spaceV(10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView zoomBtn = chipToggle(t("Zoom 100%"), false, null);
        zoomBtn.setOnClickListener(v -> {
            zoomed[0] = !zoomed[0];
            zoomBtn.setText(zoomed[0] ? t("Fit Screen") : t("Zoom 100%"));
            renderPhoto.run();
        });
        bar.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bar.addView(spaceH(10));
        bar.addView(actionButton(R.drawable.ic_close, t("Close"), true, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(bar);

        dlg.setContentView(root);
        dlg.show();
    }

    private void showEditTaxDialog(TaxRecord rec, boolean isUpdate) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(LiquidGlass.surface(this, 20, lightTheme, 0, false));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(t("Confirm Tax Invoice"));
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(8));

        Bitmap thumb = decodeSampledBitmap(rec.imagePath, 720, 480);
        if (thumb != null) {
            ImageView pv = new ImageView(this);
            pv.setImageBitmap(thumb);
            pv.setAdjustViewBounds(true);
            pv.setMaxHeight(dp(130));
            pv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            pv.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
            pv.setPadding(dp(4), dp(4), dp(4), dp(4));
            pv.setOnClickListener(v -> showFullPhotoDialog(rec.imagePath));
            box.addView(pv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(spaceV(8));
        }

        final String[] types = { "INPUT_VAT", "OUTPUT_VAT", "WHT" };
        final String[] typeLabels = { t("Input VAT"), t("Output VAT"), t("WHT") };
        final String[] selType = { rec.docType != null && !rec.docType.isEmpty() ? rec.docType : "INPUT_VAT" };
        LinearLayout typeRow = new LinearLayout(this);
        typeRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] typeBtns = new TextView[3];
        Runnable refreshTypes = () -> {
            for (int i = 0; i < 3; i++) {
                boolean act = types[i].equals(selType[0]);
                typeBtns[i].setBackground(act
                        ? LiquidGlass.solidPill(this, 10, docTypeColor(types[i]))
                        : LiquidGlass.mutedPill(this, 10, lightTheme));
                typeBtns[i].setTextColor(act ? Color.WHITE : LiquidGlass.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < 3; i++) {
            final String tp = types[i];
            if (i > 0) typeRow.addView(spaceH(6));
            TextView tb = chipToggle(typeLabels[i], tp.equals(selType[0]), v -> {
                selType[0] = tp;
                refreshTypes.run();
            });
            tb.setTextSize(12f);
            typeBtns[i] = tb;
            typeRow.addView(tb, new LinearLayout.LayoutParams(0, dp(38), 1f));
        }
        refreshTypes.run();
        box.addView(typeRow);
        box.addView(spaceV(10));

        EditText vEt = inputField(t("Vendor / Company"), rec.vendorName);
        box.addView(vEt);
        box.addView(spaceV(8));

        LinearLayout idInvRow = new LinearLayout(this);
        idInvRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText taxIdEt = inputField(t("Tax ID"), rec.taxId != null ? rec.taxId : "");
        taxIdEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        idInvRow.addView(taxIdEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        idInvRow.addView(spaceH(8));
        EditText invEt = inputField(t("Invoice No."), rec.invoiceNo != null ? rec.invoiceNo : "");
        idInvRow.addView(invEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(idInvRow);
        box.addView(spaceV(8));

        LinearLayout totDate = new LinearLayout(this);
        totDate.setOrientation(LinearLayout.HORIZONTAL);
        EditText totEt = inputField(t("Grand Total"), rec.grandTotal > 0 ? String.format(Locale.US, "%.2f", rec.grandTotal) : "");
        totEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        totDate.addView(totEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        totDate.addView(spaceH(8));
        EditText dateEt = inputField(t("Date"), rec.dateText != null ? rec.dateText : "");
        totDate.addView(dateEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(totDate);
        box.addView(spaceV(8));

        LinearLayout vatRow = new LinearLayout(this);
        vatRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText subEt = inputField(t("Subtotal"), rec.subtotal > 0 ? String.format(Locale.US, "%.2f", rec.subtotal) : "");
        subEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        vatRow.addView(subEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        vatRow.addView(spaceH(8));
        EditText vatEt = inputField(t("VAT 7%"), rec.vatAmount > 0 ? String.format(Locale.US, "%.2f", rec.vatAmount) : "");
        vatEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        vatRow.addView(vatEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        vatRow.addView(spaceH(8));
        EditText whtEt = inputField(t("WHT"), rec.whtAmount > 0 ? String.format(Locale.US, "%.2f", rec.whtAmount) : "");
        whtEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        vatRow.addView(whtEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        box.addView(vatRow);
        box.addView(spaceV(8));

        TextView autoVatBtn = chipToggle(t("Auto 7% VAT"), false, v -> {
            double total = parseEditNum(totEt);
            if (total > 0) {
                double vat = TaxInvoiceParser.round2(total * 7.0 / 107.0);
                double sub = TaxInvoiceParser.round2(total - vat);
                subEt.setText(String.format(Locale.US, "%.2f", sub));
                vatEt.setText(String.format(Locale.US, "%.2f", vat));
            }
        });
        autoVatBtn.setTextSize(12f);
        autoVatBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        box.addView(autoVatBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));
        box.addView(spaceV(10));

        TextView detLabel = new TextView(this);
        detLabel.setText(t("Invoice Details"));
        detLabel.setTextSize(12f);
        detLabel.setTypeface(Typeface.DEFAULT_BOLD);
        detLabel.setTextColor(LiquidGlass.textMuted(lightTheme));
        box.addView(detLabel);
        box.addView(spaceV(4));

        EditText detEt = inputField(t("Invoice Details"),
                rec.detailText != null ? TaxInvoiceParser.sanitizeStoredDetail(rec.detailText) : "");
        detEt.setMinLines(3);
        detEt.setMaxLines(6);
        detEt.setTextSize(13.5f);
        detEt.setGravity(Gravity.TOP | Gravity.START);
        box.addView(detEt);

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(12));

        outer.addView(actionButton(R.drawable.ic_save, t(isUpdate ? "Save Changes" : "Save to Vault"), true, v -> {
            rec.docType = selType[0];
            rec.vendorName = vEt.getText().toString().trim();
            if (rec.vendorName.isEmpty()) rec.vendorName = "Vendor";
            rec.taxId = taxIdEt.getText().toString().trim();
            rec.invoiceNo = invEt.getText().toString().trim();
            String dt = dateEt.getText().toString().trim();
            if (!dt.isEmpty()) rec.dateText = dt;
            rec.grandTotal = parseEditNum(totEt);
            rec.subtotal = parseEditNum(subEt);
            rec.vatAmount = parseEditNum(vatEt);
            rec.whtAmount = parseEditNum(whtEt);
            if (rec.grandTotal > 0 && rec.subtotal == 0) {
                rec.subtotal = TaxInvoiceParser.round2(Math.max(0.0, rec.grandTotal - rec.vatAmount));
            }
            rec.vatRate = rec.vatAmount > 0 ? 7.0 : 0.0;
            rec.detailText = detEt.getText().toString().trim();
            if (isUpdate) TaxVaultStore.update(this, rec);
            else TaxVaultStore.add(this, rec);
            dlg.dismiss();
            currentTab = TAB_VAULT;
            Toast.makeText(this, t("Saved to VAT vault"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(dp(395), getResources().getDisplayMetrics().widthPixels - dp(24));
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.88f);
            dlg.getWindow().setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(maxH - dp(135), dp(490))));
        }
        dlg.show();
    }

    private double parseEditNum(EditText et) {
        try {
            String s = et.getText().toString().trim().replace(",", "");
            return s.isEmpty() ? 0.0 : Double.parseDouble(s);
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    private EditText inputField(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextSize(13.5f);
        et.setTextColor(LiquidGlass.textPrimary(lightTheme));
        et.setHintTextColor(LiquidGlass.textMuted(lightTheme));
        et.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        return et;
    }

    private TextView chipToggle(String txt, boolean sel, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(13f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setBackground(sel ? LiquidGlass.solidPill(this, 10, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 10, lightTheme));
        tv.setTextColor(sel ? Color.WHITE : LiquidGlass.textPrimary(lightTheme));
        if (click != null) tv.setOnClickListener(click);
        return tv;
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(LiquidGlass.surface(this, 20, lightTheme, 0, false));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Carbon Dark") : t("Switch to Ceramic Light"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QTax Pro Active (Unlimited)") : tf("Unlock QTax Pro (%s Lifetime)", price),
                !isPro, v -> { dlg.dismiss(); if (!isPro) showProPaywallDialog(); }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Tax AI Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(LiquidGlass.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        String statusStr = engineState == EngineState.READY ? t("Thai/EN Tax Invoice AI Ready 100%")
                : (engineState == EngineState.LOADING ? t("Preparing offline Thai/EN tax engine...")
                : tf("Failed to load AI model: %s", engineError));
        eb.setText(statusStr + "\n" + t("All tax invoices stay 100% on-device. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(LiquidGlass.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(LiquidGlass.surface(this, 20, lightTheme, 0, false));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QTax Pro (%s · One-Time)", price));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));
        TextView sub = new TextView(this);
        sub.setText(t("Your private SME tax vault forever — unlimited invoice scans, VAT summaries & Excel export."));
        sub.setTextSize(13f);
        sub.setTextColor(LiquidGlass.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));
        for (String pk : new String[]{
                t("Unlimited daily Tax Invoice & WHT AI scans"),
                t("Accountant-ready 11-column Excel (.xlsx) & CSV VAT reports"),
                t("100% on-device privacy with attached invoice photos")
        }) {
            TextView pv = new TextView(this);
            pv.setText("• " + pk);
            pv.setTextSize(13f);
            pv.setTextColor(LiquidGlass.textPrimary(lightTheme));
            pv.setPadding(0, dp(3), 0, dp(3));
            box.addView(pv);
        }
        box.addView(spaceV(14));
        box.addView(actionButton(R.drawable.ic_crown, tf("Unlock Forever (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void openGalleryPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        File f = new File(TaxShareProvider.getSharedDir(this), "inv_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = TaxShareProvider.getUriForFile(f);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        if (rc == REQ_CAMERA_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCameraCapture();
            else Toast.makeText(this, t("Camera permission is required to capture an invoice"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int rc, int resCode, Intent data) {
        if (resCode != RESULT_OK) return;
        if (rc == REQ_PICK_IMAGE && data != null && data.getData() != null) processInvoiceUri(data.getData());
        else if (rc == REQ_CAMERA && pendingCameraUri != null) processInvoiceUri(pendingCameraUri);
    }

    private void processInvoiceUri(Uri uri) {
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, pro)) {
            Toast.makeText(this, t("Daily free limit (5/5) reached — Unlock Pro for unlimited scans"), Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        scanning = true;
        rebuildUi();
        executor.execute(() -> {
            try {
                final String recordId = String.valueOf(System.currentTimeMillis());
                File tmp = new File(getCacheDir(), "scan_invoice.jpg");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while (is != null && (n = is.read(buf)) > 0) fos.write(buf, 0, n);
                }
                ensureEngineLoaded();
                String rawJsonOrText = nativeHandle != 0L ? QTensorOcrNative.nativeRunTextFile(nativeHandle, tmp.getAbsolutePath()) : "";
                String cleanText = TaxInvoiceParser.extractCleanOcrText(rawJsonOrText);
                String nlpJson = (nativeHandle != 0L && nlpReady && !cleanText.isEmpty())
                        ? QTensorOcrNative.nativeAnalyzeNlpJson(nativeHandle, cleanText)
                        : "";
                String savedImagePath = TaxVaultStore.saveInvoiceImage(this, tmp, recordId);
                TaxRecord parsed = TaxInvoiceParser.parse(cleanText, nlpJson, savedImagePath);
                parsed.id = recordId;
                DailyQuotaManager.consumeOne(this, pro);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    showEditTaxDialog(parsed, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    scanning = false;
                    Toast.makeText(this, t("Could not read invoice image"), Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            }
        });
    }

    private void exportVault(boolean asCsv, boolean shareAfter) {
        List<TaxRecord> items = TaxVaultStore.list(this);
        if (items.isEmpty()) {
            Toast.makeText(this, t("No invoices to export yet"), Toast.LENGTH_SHORT).show();
            return;
        }
        TableGrid grid = TaxVaultStore.toTableGrid(this, items);
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        String name = "QTax_VAT_" + ts + (asCsv ? ".csv" : ".xlsx");
        String mime = asCsv ? "text/csv" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

        executor.execute(() -> {
            try {
                if (shareAfter) {
                    File f = new File(TaxShareProvider.getSharedDir(this), name);
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        writeExportStream(fos, grid, asCsv);
                    }
                    Uri u = TaxShareProvider.getUriForFile(f);
                    runOnUiThread(() -> {
                        Intent s = new Intent(Intent.ACTION_SEND).setType(mime)
                                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(s, t("Share")));
                    });
                } else {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (u == null) throw new IllegalStateException("Downloads insert failed");
                    try (OutputStream os = getContentResolver().openOutputStream(u)) {
                        writeExportStream(os, grid, asCsv);
                    }
                    runOnUiThread(() -> Toast.makeText(this,
                            tf(asCsv ? "Exported CSV to Downloads/%s" : "Exported Excel to Downloads/%s", name),
                            Toast.LENGTH_LONG).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void writeExportStream(OutputStream os, TableGrid grid, boolean asCsv) throws Exception {
        if (asCsv) os.write(grid.toCsvUtf8Bom().getBytes(StandardCharsets.UTF_8));
        else OcrExcelExporter.writeXlsxFromGrid(os, grid, "QTax_VAT");
        os.flush();
    }

    private String formatMoney(double val) {
        return (AppLang.isThai(this) ? "฿" : "$") + String.format(Locale.US, "%,.2f", val);
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(48));
        btn.setPadding(dp(14), dp(12), dp(14), dp(12));
        btn.setBackground(primary ? LiquidGlass.solidPill(this, 14, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 14, lightTheme));
        btn.setClickable(true);
        int fg = primary ? Color.WHITE : LiquidGlass.textPrimary(lightTheme);
        btn.addView(LiquidGlass.vectorIcon(this, iconRes, 18, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14f);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View compactActionBtn(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(8), dp(8), dp(8), dp(8));
        btn.setBackground(primary ? LiquidGlass.solidPill(this, 12, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 12, lightTheme));
        btn.setClickable(true);
        int fg = primary ? Color.WHITE : LiquidGlass.textPrimary(lightTheme);
        btn.addView(LiquidGlass.vectorIcon(this, iconRes, 17, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setSingleLine(true);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View spaceV(int h) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h))); return v; }
    private View spaceH(int w) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), 1)); return v; }

    @Override public void onProStateChanged(boolean isPro) { rebuildUi(); }
    @Override public void onBillingMessage(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (proManager != null) proManager.destroy();
        if (nativeHandle != 0L) {
            long h = nativeHandle; nativeHandle = 0L;
            executor.execute(() -> QTensorOcrNative.nativeDestroy(h));
        }
        executor.shutdown();
    }
}
