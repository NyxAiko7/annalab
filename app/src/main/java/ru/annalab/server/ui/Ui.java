package ru.annalab.server.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import ru.annalab.server.R;

/**
 * Material-3 expressive pieces: pills, 24dp cards, tonal grounds, one sans family,
 * mono only for values you would copy.
 */
public final class Ui {
    public static final int FILLED = 0;
    public static final int TONAL = 1;
    public static final int TEXT = 2;
    public static final int DANGER = 3;

    public static final int GHOST = 0;
    public static final int ACCENT = 1;
    public static final int DANGER_TONE = 2;
    public static final int SECONDARY = 3;

    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface DISPLAY = MEDIUM;

    /** Copyable values only. Loaded from res/font in {@link #initFonts(Context)}. */
    public static Typeface MONO = Typeface.MONOSPACE;
    public static Typeface MONO_MEDIUM = Typeface.MONOSPACE;
    public static Typeface MONO_BOLD = Typeface.MONOSPACE;

    private static boolean fontsReady;
    private static float density = 1f;

    private Ui() {
    }

    /** Call once before building any screen. Falls back to the platform mono face. */
    public static void initFonts(Context context) {
        if (fontsReady) return;
        fontsReady = true;
        density = context.getResources().getDisplayMetrics().density;
        try {
            MONO = context.getResources().getFont(R.font.jetbrains_mono_regular);
            MONO_MEDIUM = context.getResources().getFont(R.font.jetbrains_mono_medium);
            MONO_BOLD = context.getResources().getFont(R.font.jetbrains_mono_bold);
        } catch (Exception ignored) {
            MONO = Typeface.MONOSPACE;
            MONO_MEDIUM = Typeface.MONOSPACE;
            MONO_BOLD = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        }
    }

    public static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    public static int dpf(Context context, float value) {
        return dp(context, value);
    }

    public static LinearLayout column(Context context) {
        LinearLayout v = new LinearLayout(context);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    public static LinearLayout row(Context context) {
        LinearLayout v = new LinearLayout(context);
        v.setOrientation(LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    public static TextView text(Context context, CharSequence value, float sizeSp, int color,
                                boolean medium) {
        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setTypeface(medium ? MEDIUM : REGULAR);
        v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(context, 2), 1f);
        return v;
    }

    /** Monospace for values you would copy: addresses, paths, codes. */
    public static TextView mono(Context context, CharSequence value, float sizeSp, int color,
                                boolean medium) {
        TextView v = text(context, value, sizeSp, color, false);
        v.setTypeface(medium ? MONO_MEDIUM : MONO);
        v.setFontFeatureSettings("tnum");
        return v;
    }

    /** Large reading in the one sans family; tabular numerals. */
    public static TextView display(Context context, CharSequence value, float sizeSp, int color) {
        TextView v = text(context, value, sizeSp, color, true);
        v.setFontFeatureSettings("tnum");
        return v;
    }

    public static TextView overline(Context context, Palette p, CharSequence value) {
        TextView v = text(context, value, 12, p.muted, false);
        v.setLetterSpacing(0.02f);
        v.setSingleLine(true);
        return v;
    }

    public static TextView title(Context context, Palette p, CharSequence value) {
        return text(context, value, 16, p.onSurface, true);
    }

    public static TextView hint(Context context, Palette p, CharSequence value) {
        return text(context, value, 12.5f, p.muted, false);
    }

    public static TextView caption(Context context, Palette p, CharSequence value) {
        return text(context, value, 13, p.muted, false);
    }

    public static void tabular(TextView v) {
        v.setFontFeatureSettings("tnum");
    }

    public static void setMargins(View view, int left, int top, int right, int bottom) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp =
                (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        lp.setMargins(left, top, right, bottom);
        view.setLayoutParams(lp);
    }

    public static View space(Context context, int heightDp) {
        Space s = new Space(context);
        s.setLayoutParams(new LinearLayout.LayoutParams(1, dp(context, heightDp)));
        return s;
    }

    public static View divider(Context context, Palette p) {
        View v = new View(context);
        v.setBackgroundColor(p.outlineVariant);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1))));
        return v;
    }

    public static View dot(Context context, int color, int sizeDp) {
        View v = new View(context);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp)));
        return v;
    }

    public static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable roundedStroke(int color, float radiusPx, int strokeColor) {
        GradientDrawable g = rounded(color, radiusPx);
        g.setStroke(oneDp(), strokeColor);
        return g;
    }

    /** One device pixel per dp, whatever the density. */
    private static int oneDp() {
        return Math.max(1, Math.round(density));
    }

    private static GradientDrawable panel(Palette p, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(p.surfaceBright);
        g.setCornerRadius(radiusPx);
        g.setStroke(oneDp(), p.outlineVariant);
        return g;
    }

    public static Drawable ripple(int fill, float radiusPx, int rippleColor) {
        GradientDrawable content = rounded(fill, radiusPx);
        GradientDrawable mask = rounded(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public static Drawable rippleStroke(int fill, float radiusPx, int strokeColor, int rippleColor) {
        GradientDrawable content = roundedStroke(fill, radiusPx, strokeColor);
        GradientDrawable mask = rounded(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /** A 24dp card: tone, a hairline, no shadow. */
    public static LinearLayout card(Context context, Palette p) {
        LinearLayout card = column(context);
        card.setBackground(panel(p, dp(context, 24)));
        card.setPadding(dp(context, 20), dp(context, 20),
                dp(context, 20), dp(context, 18));
        return card;
    }

    public static LinearLayout cardTight(Context context, Palette p) {
        LinearLayout card = column(context);
        card.setBackground(panel(p, dp(context, 24)));
        card.setPadding(dp(context, 6), dp(context, 6),
                dp(context, 6), dp(context, 6));
        return card;
    }

    public static ImageView icon(Context context, int res, int sizeDp, int color) {
        ImageView v = new ImageView(context);
        v.setImageResource(res);
        v.setColorFilter(color);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    /** 44dp round target. */
    public static FrameLayout iconButton(Context context, Palette p, int res, String label,
                                         int tone) {
        FrameLayout box = new FrameLayout(context);
        int bg;
        int fg;
        int ripple;
        if (tone == ACCENT) {
            bg = p.primary;
            fg = p.onPrimary;
            ripple = Palette.withAlpha(p.onPrimary, 0.18f);
        } else if (tone == DANGER_TONE) {
            bg = p.errorContainer;
            fg = p.onErrorContainer;
            ripple = Palette.withAlpha(p.error, 0.18f);
        } else if (tone == GHOST) {
            bg = p.surfaceContainer;
            fg = p.onSurface;
            ripple = Palette.withAlpha(p.onSurface, 0.10f);
        } else {
            bg = p.secondaryContainer;
            fg = p.onSecondaryContainer;
            ripple = Palette.withAlpha(p.onSecondaryContainer, 0.16f);
        }
        box.setBackground(ripple(bg, dp(context, 100), ripple));
        box.setClickable(true);
        box.setFocusable(true);
        box.setContentDescription(label);
        if (Build.VERSION.SDK_INT >= 26) box.setTooltipText(label);
        box.setLayoutParams(new FrameLayout.LayoutParams(dp(context, 44), dp(context, 44)));
        ImageView icon = icon(context, res, 20, fg);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                dp(context, 20), dp(context, 20));
        ilp.gravity = Gravity.CENTER;
        box.addView(icon, ilp);
        return box;
    }

    public static UiButton button(Context context, Palette p, CharSequence label, int kind) {
        return new UiButton(context, p, label, kind);
    }

    public static TextView chip(Context context, Palette p, CharSequence label, int bg, int fg) {
        TextView v = text(context, label, 12, fg, true);
        v.setBackground(rounded(bg, dp(context, 100)));
        v.setPadding(dp(context, 11), dp(context, 5), dp(context, 11), dp(context, 5));
        v.setGravity(Gravity.CENTER);
        return v;
    }

    public static LinearLayout statusChip(Context context, Palette p, String label, String tone) {
        LinearLayout box = row(context);
        box.setBackground(rounded(p.statusBg(tone), dp(context, 100)));
        box.setPadding(dp(context, 10), dp(context, 5), dp(context, 11), dp(context, 5));
        View dot = dot(context, p.statusDot(tone), 6);
        box.addView(dot);
        TextView t = text(context, label, 12, p.statusFg(tone), true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(context, 6);
        box.addView(t, tlp);
        return box;
    }

    /** Card / group title, 16 medium. */
    public static LinearLayout sectionLabel(Context context, Palette p, CharSequence value) {
        LinearLayout row = row(context);
        TextView label = text(context, value, 16, p.onSurface, true);
        label.setSingleLine(true);
        row.addView(label);
        return row;
    }

    public static FrameLayout iconBadge(Context context, Palette p, int res, int bg, int fg,
                                        int sizeDp, int iconDp) {
        FrameLayout box = new FrameLayout(context);
        box.setBackground(rounded(bg, dp(context, 16)));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                dp(context, iconDp), dp(context, iconDp));
        ilp.gravity = Gravity.CENTER;
        box.addView(icon(context, res, iconDp, fg), ilp);
        return box;
    }

    public static LinearLayout actionTile(Context context, Palette p, int res, String label,
                                          String tone) {
        int bg;
        int fg;
        if ("danger".equals(tone)) {
            bg = p.errorContainer;
            fg = p.onErrorContainer;
        } else if ("accent".equals(tone)) {
            bg = p.primaryContainer;
            fg = p.onPrimaryContainer;
        } else {
            bg = p.secondaryContainer;
            fg = p.onSecondaryContainer;
        }
        LinearLayout tile = column(context);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(0, dp(context, 10), 0, dp(context, 8));
        tile.setBackground(ripple(Color.TRANSPARENT, dp(context, 16),
                Palette.withAlpha(fg, 0.12f)));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setContentDescription(label);

        FrameLayout badge = iconBadge(context, p, res, bg, fg, 40, 20);
        tile.addView(badge, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));

        TextView labelView = text(context, label, 12.5f, p.onSurface, true);
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(context, 7);
        tile.addView(labelView, tlp);
        return tile;
    }

    public static TextView codeChip(Context context, Palette p, String code) {
        TextView v = mono(context, code, 11.5f, p.onSurface, false);
        v.setBackground(rippleStroke(p.surfaceContainer, dp(context, 100),
                p.outlineVariant, Palette.withAlpha(p.onSurface, 0.10f)));
        v.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(x -> copy(context, code, code));
        return v;
    }

    public static LinearLayout notice(Context context, Palette p, String message, String code,
                                      boolean info, String action, Runnable onAction) {
        LinearLayout box = row(context);
        int bg = info ? p.tertiaryContainer : p.errorContainer;
        int fg = info ? p.onTertiaryContainer : p.onErrorContainer;
        box.setBackground(rounded(bg, dp(context, 16)));
        box.setPadding(dp(context, 14), dp(context, 12),
                dp(context, 14), dp(context, 12));
        box.setGravity(Gravity.TOP);
        ImageView icon = icon(context, info ? R.drawable.info : R.drawable.warning, 18, fg);
        box.addView(icon);
        LinearLayout column = column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = dp(context, 10);
        box.addView(column, clp);
        TextView t = text(context, message, 13, fg, false);
        column.addView(t);
        if (!TextUtils.isEmpty(code)) {
            LinearLayout codeRow = row(context);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(context, 6);
            codeRow.addView(codeChip(context, p, code));
            column.addView(codeRow, rlp);
        }
        if (!TextUtils.isEmpty(action) && onAction != null) {
            TextView a = text(context, action, 13, fg, true);
            a.setPadding(dp(context, 10), 0, dp(context, 2), 0);
            a.setGravity(Gravity.CENTER);
            a.setMinHeight(dp(context, 44));
            a.setClickable(true);
            a.setFocusable(true);
            a.setOnClickListener(v -> onAction.run());
            box.addView(a);
        }
        return box;
    }

    public static LinearLayout loading(Context context, Palette p, String label) {
        LinearLayout card = card(context, p);
        LinearLayout r = row(context);
        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleSmall);
        bar.setIndeterminateTintList(ColorStateList.valueOf(p.primary));
        bar.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        r.addView(bar);
        TextView t = text(context, label, 13, p.muted, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(context, 12);
        r.addView(t, lp);
        card.addView(r);
        return card;
    }

    public static LinearLayout empty(Context context, Palette p, int iconRes, String title,
                                     String message) {
        LinearLayout card = card(context, p);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(context, 20), dp(context, 30), dp(context, 20), dp(context, 30));
        FrameLayout badge = iconBadge(context, p, iconRes, p.surfaceContainer, p.muted, 56, 28);
        card.addView(badge, new LinearLayout.LayoutParams(dp(context, 56), dp(context, 56)));
        TextView t = text(context, title, 16, p.onSurface, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(context, 14);
        t.setGravity(Gravity.CENTER);
        card.addView(t, tlp);
        TextView m = text(context, message, 13, p.muted, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(context, 4);
        m.setGravity(Gravity.CENTER);
        card.addView(m, mlp);
        return card;
    }

    public static PillEditText input(Context context, Palette p, String hint, boolean mono) {
        return new PillEditText(context, p, hint, mono);
    }

    public static LinearLayout field(Context context, Palette p, String label, View control) {
        LinearLayout f = column(context);
        TextView l = overline(context, p, label);
        f.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(context, 6);
        f.addView(control, lp);
        return f;
    }

    public static Segmented segmented(Context context, Palette p, String[] labels, int selected,
                                      Segmented.OnChange onChange) {
        return new Segmented(context, p, labels, selected, onChange);
    }

    public static ProgressBar progress(Context context, Palette p) {
        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleSmall);
        bar.setIndeterminateTintList(ColorStateList.valueOf(p.primary));
        return bar;
    }

    public static void toast(Activity activity, Palette p, String message) {
        if (activity == null || activity.isFinishing()) return;
        TextView v = text(activity, message, 13, p.surface, false);
        v.setBackground(rounded(p.onSurface, dp(activity, 100)));
        v.setPadding(dp(activity, 18), dp(activity, 12),
                dp(activity, 18), dp(activity, 12));
        v.setElevation(dp(activity, 8));
        v.setMaxWidth(dp(activity, 330));
        Toast toast = new Toast(activity);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setView(v);
        toast.setGravity(Gravity.BOTTOM, 0, dp(activity, 104));
        toast.show();
    }

    public static void copy(Context context, String label, String value) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, value));
        toast(context instanceof Activity ? (Activity) context : null,
                Palette.get(context), "Скопировано");
    }

    public static void animateIn(View view) {
        if (view == null) return;
        if (Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(dp(view.getContext(), 8));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(320)
                .setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f))
                .start();
    }

    public static void hideKeyboard(Activity activity) {
        View focus = activity.getCurrentFocus();
        if (focus == null) return;
        InputMethodManager imm = (InputMethodManager)
                activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    public static boolean isNight(Context context) {
        return ThemeManager.isDark(context);
    }

    public static HorizontalScrollView horizontal(Context context, View content) {
        HorizontalScrollView h = new HorizontalScrollView(context);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipToPadding(false);
        h.addView(content);
        return h;
    }

    /** Near-black or white, whichever reads on the given fill. */
    public static int readableOn(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        double luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
        return luminance > 0.55 ? 0xFF141414 : 0xFFFFFFFF;
    }

    // ── Button ──────────────────────────────────────────────────────────────

    public static final class UiButton extends TextView {
        private final Palette palette;
        private final int kind;

        UiButton(Context context, Palette p, CharSequence label, int kind) {
            super(context);
            this.palette = p;
            this.kind = kind;
            setText(label);
            setTextSize(14);
            setTypeface(MEDIUM);
            setGravity(Gravity.CENTER);
            setIncludeFontPadding(false);
            setSingleLine(true);
            setMinHeight(dp(context, 44));
            setPadding(dp(context, 20), 0, dp(context, 20), 0);
            setClickable(true);
            setFocusable(true);
            setAllCaps(false);
            update();
        }

        private void update() {
            Context c = getContext();
            int fill;
            int fg;
            int rippleColor;
            int stroke = Color.TRANSPARENT;
            switch (kind) {
                case TONAL:
                    fill = palette.secondaryContainer;
                    fg = palette.onSecondaryContainer;
                    rippleColor = Palette.withAlpha(fg, 0.12f);
                    break;
                case TEXT:
                    fill = Color.TRANSPARENT;
                    fg = palette.primary;
                    rippleColor = Palette.withAlpha(fg, 0.10f);
                    break;
                case DANGER:
                    fill = Color.TRANSPARENT;
                    fg = palette.error;
                    stroke = Palette.withAlpha(palette.error, 0.55f);
                    rippleColor = Palette.withAlpha(palette.error, 0.10f);
                    break;
                default:
                    fill = palette.primary;
                    fg = palette.onPrimary;
                    rippleColor = Palette.withAlpha(fg, 0.18f);
                    break;
            }
            setTextColor(fg);
            if (stroke != Color.TRANSPARENT) {
                setBackground(rippleStroke(fill, dp(c, 100), stroke, rippleColor));
            } else {
                setBackground(ripple(fill, dp(c, 100), rippleColor));
            }
            setAlpha(isEnabled() ? 1f : 0.38f);
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            setAlpha(enabled ? 1f : 0.38f);
        }

        public UiButton block() {
            return this;
        }
    }

    // ── Field ───────────────────────────────────────────────────────────────

    public static final class PillEditText extends EditText {
        private final Palette palette;
        private final boolean mono;
        private boolean invalid;

        PillEditText(Context context, Palette p, String hint, boolean mono) {
            super(context);
            this.palette = p;
            this.mono = mono;
            setHint(hint);
            setHintTextColor(Palette.withAlpha(p.muted, 0.85f));
            setTextColor(p.onSurface);
            setTextSize(14);
            setTypeface(mono ? MONO : REGULAR);
            setIncludeFontPadding(false);
            setSingleLine(true);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(context, 18), 0, dp(context, 18), 0);
            setMinHeight(dp(context, 44));
            setBackground(null);
            setSelectAllOnFocus(false);
            setHighlightColor(Palette.withAlpha(p.primary, 0.25f));
            setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    | (mono ? InputType.TYPE_TEXT_VARIATION_URI
                    : InputType.TYPE_TEXT_VARIATION_NORMAL));
            paintBackground();
        }

        public void setInvalid(boolean value) {
            invalid = value;
            paintBackground();
        }

        private void paintBackground() {
            Context c = getContext();
            float radius = dp(c, 100);
            int fill = palette.surfaceBright;
            int border;
            int width;
            if (invalid) {
                border = palette.error;
                width = 2;
            } else if (hasFocus()) {
                border = palette.primary;
                width = 2;
            } else {
                border = palette.outline;
                width = 1;
            }
            GradientDrawable ring = new GradientDrawable();
            ring.setColor(Color.TRANSPARENT);
            ring.setCornerRadius(radius);
            ring.setStroke(dp(c, width), border);
            GradientDrawable inner = rounded(fill, radius);
            setBackground(new LayerDrawable(new Drawable[]{
                    ring, new InsetDrawable(inner, dp(c, width), dp(c, width),
                    dp(c, width), dp(c, width))
            }));
            // A replacement background can drop the content inset on some builds.
            setPadding(dp(c, 18), 0, dp(c, 18), 0);
        }

        @Override
        protected void onFocusChanged(boolean focused, int direction,
                                      android.graphics.Rect previouslyFocusedRect) {
            super.onFocusChanged(focused, direction, previouslyFocusedRect);
            paintBackground();
        }
    }

    // ── Segmented pill ──────────────────────────────────────────────────────

    public static final class Segmented extends LinearLayout {
        public interface OnChange {
            void onChanged(int index);
        }

        private final Palette palette;
        private final List<TextView> tabs = new ArrayList<>();
        private int selected;
        private final OnChange onChange;

        Segmented(Context context, Palette p, String[] labels, int selected, OnChange onChange) {
            super(context);
            this.palette = p;
            this.selected = selected;
            this.onChange = onChange;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(rounded(p.surfaceContainer, dp(context, 100)));
            setPadding(dp(context, 4), dp(context, 4),
                    dp(context, 4), dp(context, 4));
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                TextView tab = text(context, labels[i], 13, p.muted, true);
                tab.setGravity(Gravity.CENTER);
                tab.setSingleLine(true);
                tab.setMinHeight(dp(context, 38));
                tab.setPadding(dp(context, 8), 0, dp(context, 8), 0);
                tab.setClickable(true);
                tab.setFocusable(true);
                tab.setOnClickListener(v -> choose(index));
                tabs.add(tab);
                addView(tab, new LinearLayout.LayoutParams(
                        0, dp(context, 38), 1f));
            }
            paint();
        }

        private void choose(int index) {
            if (index == selected) return;
            selected = index;
            paint();
            if (onChange != null) onChange.onChanged(index);
        }

        public void setSelected(int index) {
            if (index < 0 || index >= tabs.size()) return;
            selected = index;
            paint();
        }

        private void paint() {
            for (int i = 0; i < tabs.size(); i++) {
                boolean on = i == selected;
                TextView tab = tabs.get(i);
                tab.setTextColor(on ? palette.onSurface : palette.muted);
                tab.setBackground(on
                        ? rippleStroke(palette.surfaceBright, dp(getContext(), 100),
                        palette.outlineVariant, Palette.withAlpha(palette.onSurface, 0.08f))
                        : ripple(Color.TRANSPARENT, dp(getContext(), 100),
                        Palette.withAlpha(palette.onSurface, 0.06f)));
            }
        }
    }
}
