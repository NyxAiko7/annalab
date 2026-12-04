package ru.annalab.server.ui;

import android.content.Context;

/**
 * Colour roles. The palette is sampled from the supplied drawing:
 * #75B2CA (ground) and #29518A (silhouette). Screens name roles, never raw hex.
 */
public final class Palette {
    public final boolean dark;

    public final int surface;
    public final int surfaceContainer;
    public final int surfaceContainerHigh;
    public final int surfaceBright;
    public final int onSurface;
    public final int muted;

    public final int primary;
    public final int onPrimary;
    public final int primaryContainer;
    public final int onPrimaryContainer;
    public final int secondaryContainer;
    public final int onSecondaryContainer;
    public final int tertiaryContainer;
    public final int onTertiaryContainer;
    public final int accentIcon;

    public final int error;
    public final int errorContainer;
    public final int onErrorContainer;

    public final int outline;
    public final int outlineVariant;

    public final int statusOkBg;
    public final int statusOkFg;
    public final int statusOkDot;
    public final int statusNeutralBg;
    public final int statusNeutralFg;
    public final int statusNeutralDot;
    public final int statusErrorBg;
    public final int statusErrorFg;
    public final int statusErrorDot;

    public final int scrim;

    private Palette(boolean dark, int surface, int surfaceContainer, int surfaceContainerHigh,
                    int surfaceBright, int onSurface, int muted,
                    int primary, int onPrimary, int primaryContainer, int onPrimaryContainer,
                    int secondaryContainer, int onSecondaryContainer,
                    int tertiaryContainer, int onTertiaryContainer, int accentIcon,
                    int error, int errorContainer, int onErrorContainer,
                    int outline, int outlineVariant,
                    int statusOkBg, int statusOkFg, int statusOkDot,
                    int statusNeutralBg, int statusNeutralFg, int statusNeutralDot,
                    int statusErrorBg, int statusErrorFg, int statusErrorDot,
                    int scrim) {
        this.dark = dark;
        this.surface = surface;
        this.surfaceContainer = surfaceContainer;
        this.surfaceContainerHigh = surfaceContainerHigh;
        this.surfaceBright = surfaceBright;
        this.onSurface = onSurface;
        this.muted = muted;
        this.primary = primary;
        this.onPrimary = onPrimary;
        this.primaryContainer = primaryContainer;
        this.onPrimaryContainer = onPrimaryContainer;
        this.secondaryContainer = secondaryContainer;
        this.onSecondaryContainer = onSecondaryContainer;
        this.tertiaryContainer = tertiaryContainer;
        this.onTertiaryContainer = onTertiaryContainer;
        this.accentIcon = accentIcon;
        this.error = error;
        this.errorContainer = errorContainer;
        this.onErrorContainer = onErrorContainer;
        this.outline = outline;
        this.outlineVariant = outlineVariant;
        this.statusOkBg = statusOkBg;
        this.statusOkFg = statusOkFg;
        this.statusOkDot = statusOkDot;
        this.statusNeutralBg = statusNeutralBg;
        this.statusNeutralFg = statusNeutralFg;
        this.statusNeutralDot = statusNeutralDot;
        this.statusErrorBg = statusErrorBg;
        this.statusErrorFg = statusErrorFg;
        this.statusErrorDot = statusErrorDot;
        this.scrim = scrim;
    }

    private static final Palette LIGHT = new Palette(
            false,
            0xFFF2F7FA, // surface
            0xFFE8F0F4, // surface-container
            0xFFDDE9EF, // surface-container-high
            0xFFFFFFFF, // surface-bright
            0xFF142A3B, // on-surface
            0xFF5C7182, // muted
            0xFF29518A, // primary — sampled silhouette
            0xFFFFFFFF, // on-primary
            0xFFD7E8F2, // primary-container
            0xFF183650, // on-primary-container
            0xFFE2EDF2, // secondary-container
            0xFF24445A, // on-secondary-container
            0xFFF2EADB, // tertiary-container
            0xFF4A3A1F, // on-tertiary-container
            0xFF75B2CA, // accent-icon — sampled ground
            0xFFB34A41, // error
            0xFFF8E3E0, // error-container
            0xFF5A1C18, // on-error-container
            0xFFA8BCC9, // outline
            0xFFD9E5EB, // outline-variant
            0xFFDDF1E7, 0xFF24634D, 0xFF2E8666,
            0xFFE9EFF3, 0xFF506675, 0xFF708595,
            0xFFF8E3E0, 0xFF8F322B, 0xFFC05248,
            0xFF0B1B26
    );

    private static final Palette DARK = new Palette(
            true,
            0xFF081722, // surface
            0xFF102430,
            0xFF17313F,
            0xFF1B3949,
            0xFFE3EFF4,
            0xFF9DB3C0,
            0xFF8FCADF, // primary in the dark
            0xFF062B39,
            0xFF1E4C61,
            0xFFCCEAF4,
            0xFF244B5F,
            0xFFC4DFEA,
            0xFF3D3524,
            0xFFF0DFC2,
            0xFF75B2CA,
            0xFFF2AAA2,
            0xFF4A2523,
            0xFFFADBD7,
            0xFF426070,
            0xFF223B49,
            0xFF12382D, 0xFF8ED9BA, 0xFF56B992,
            0xFF1A303C, 0xFFB1C6D0, 0xFF8098A4,
            0xFF3F2321, 0xFFF0B0A9, 0xFFDD7F75,
            0xFF000000
    );

    public static Palette get(Context context) {
        return ThemeManager.isDark(context) ? DARK : LIGHT;
    }

    public static int withAlpha(int color, float alpha) {
        int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int mix(int a, int b, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public int statusBg(String tone) {
        if ("ok".equals(tone)) return statusOkBg;
        if ("error".equals(tone)) return statusErrorBg;
        return statusNeutralBg;
    }

    public int statusFg(String tone) {
        if ("ok".equals(tone)) return statusOkFg;
        if ("error".equals(tone)) return statusErrorFg;
        return statusNeutralFg;
    }

    public int statusDot(String tone) {
        if ("ok".equals(tone)) return statusOkDot;
        if ("error".equals(tone)) return statusErrorDot;
        return statusNeutralDot;
    }
}
