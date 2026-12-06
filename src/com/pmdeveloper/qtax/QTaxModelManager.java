package com.pmdeveloper.qtax;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Unpacks and validates the bundled lightweight QTensor Text OCR + OpenThai NLP Lite models:
 * openthai22_text.qocr (~8.2 MB) and openthai20_nlp_lite.qnlp (~30.4 MB).
 */
public final class QTaxModelManager {

    public static final String ASSET_TEXT = "models/openthai22_text.qocr";
    public static final String FILE_TEXT = "openthai22_text.qocr";
    public static final String ASSET_NLP = "models/openthai20_nlp_lite.qnlp";
    public static final String FILE_NLP = "openthai20_nlp_lite.qnlp";

    private final Context ctx;
    private final File modelsDir;

    public QTaxModelManager(Context context) {
        this.ctx = context.getApplicationContext();
        this.modelsDir = new File(this.ctx.getFilesDir(), "models");
        if (!this.modelsDir.exists()) {
            this.modelsDir.mkdirs();
        }
    }

    public File ensureTextModel() throws IOException {
        return ensureAsset(ASSET_TEXT, FILE_TEXT, 1024L * 1024L);
    }

    public File ensureNlpModel() throws IOException {
        return ensureAsset(ASSET_NLP, FILE_NLP, 1024L * 1024L);
    }

    private File ensureAsset(String assetPath, String fileName, long minBytes) throws IOException {
        if (!modelsDir.exists()) {
            modelsDir.mkdirs();
        }
        File dst = new File(modelsDir, fileName);
        if (dst.exists() && dst.length() >= minBytes) {
            return dst;
        }
        File tmp = new File(modelsDir, fileName + ".tmp");
        try (InputStream in = ctx.getAssets().open(assetPath);
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
        if (dst.exists()) {
            dst.delete();
        }
        if (!tmp.renameTo(dst)) {
            throw new IOException("Cannot finalize model file: " + dst.getAbsolutePath());
        }
        return dst;
    }
}
