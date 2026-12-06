package com.pmdeveloper.qtax;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Executive SME Ceramic Light / Carbon Dark design tokens + Single Executive Teal (#0F766E) accent (KAIZEN-009).
 */
public final class LiquidGlass {
    public static final int ACCENT = Color.parseColor("#0F766E");
    public static final int ACCENT_DARK = Color.parseColor("#14B8A6");
    public static final int VAT_GREEN = Color.parseColor("#059669");
    public static final int TAX_AMBER = Color.parseColor("#D97706");
    public static final int DUE_RED = Color.parseColor("#DC2626");

    private LiquidGlass() {}

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static int accent(boolean light) { return light ? ACCENT : ACCENT_DARK; }
    public static int textPrimary(boolean light) { return light ? Color.parseColor("#0F172A") : Color.parseColor("#FAFAFA"); }
    public static int textMuted(boolean light) { return light ? Color.parseColor("#64748B") : Color.parseColor("#A1A1AA"); }
    public static int hairline(boolean light) { return light ? Color.parseColor("#E2E8F0") : Color.parseColor("#27272A"); }

    public static Drawable canvasBackdrop(boolean light) {
        if (light) return new ColorDrawable(Color.parseColor("#F5F5F7"));
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#09090B"), Color.parseColor("#0B1413")});
    }

    public static Drawable surface(Context ctx, int radiusDp, boolean light, int accentTint, boolean interactive) {
        int rPx = dp(ctx, radiusDp);
        int fillCol, strokeCol, strokeW;
        if (accentTint != 0) {
            int cr = Color.red(accentTint), cg = Color.green(accentTint), cb = Color.blue(accentTint);
            int base = light ? Color.WHITE : Color.parseColor("#18181B");
            fillCol = blendOver(base, cr, cg, cb, light ? 0.06f : 0.12f);
            strokeCol = Color.argb(light ? 190 : 185, cr, cg, cb);
            strokeW = Math.max(2, dp(ctx, 1));
        } else {
            fillCol = light ? Color.WHITE : Color.parseColor("#18181B");
            strokeCol = hairline(light);
            strokeW = Math.max(1, dp(ctx, 1));
        }
        GradientDrawable body = new GradientDrawable();
        body.setColor(fillCol);
        body.setCornerRadius(rPx);
        body.setStroke(strokeW, strokeCol);
        if (!interactive) return body;
        int rippleColor = light ? Color.argb(24, 15, 23, 42) : Color.argb(32, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask);
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable();
        body.setColor(fillColor);
        body.setCornerRadius(rPx);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(48, 255, 255, 255)), body, mask);
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable();
        body.setColor(light ? Color.parseColor("#EEF4F3") : Color.parseColor("#27272A"));
        body.setCornerRadius(rPx);
        body.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#D5E3E0") : Color.parseColor("#3F3F46"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(22, 15, 23, 42) : Color.argb(32, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
    }

    public static Drawable iconBadge(Context ctx, int radiusDp, boolean light, int tint) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable gd = new GradientDrawable();
        int cr = Color.red(tint), cg = Color.green(tint), cb = Color.blue(tint);
        int base = light ? Color.WHITE : Color.parseColor("#18181B");
        gd.setColor(blendOver(base, cr, cg, cb, light ? 0.12f : 0.22f));
        gd.setCornerRadius(rPx);
        return gd;
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    private static int blendOver(int base, int r, int g, int b, float a) {
        int br = Color.red(base), bg = Color.green(base), bb = Color.blue(base);
        return Color.rgb(
                Math.round(br * (1f - a) + r * a),
                Math.round(bg * (1f - a) + g * a),
                Math.round(bb * (1f - a) + b * a));
    }
}
