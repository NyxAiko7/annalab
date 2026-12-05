package ru.annalab.server.ui;

import android.content.Context;

/**
 * Colour roles, sampled from the app artwork: deep navy hair and a pale steel-blue ground.
 *
 * Light theme: cool paper page, white cards, navy ink.
 * Dark theme: navy charcoal with pale-blue signal accents.
 * Screens name roles, never raw hex.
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

    /** Terminal surface stays dark in both themes, like a real shell window. */
    public final int terminal;
    public final int terminalBar;
    public final int terminalText;
    public final int terminalMuted;
    public final int terminalPrompt;
    public final int terminalError;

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
                    int scrim,
                    int terminal, int terminalBar, int terminalText, int terminalMuted,
                    int terminalPrompt, int terminalError) {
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
        this.terminal = terminal;
        this.terminalBar = terminalBar;
        this.terminalText = terminalText;
        this.terminalMuted = terminalMuted;
        this.terminalPrompt = terminalPrompt;
        this.terminalError = terminalError;
    }

    private static final Palette LIGHT = new Palette(
            false,
            0xFFF6F8FB, // surface — cool paper
            0xFFECF1F6, // surface-container
            0xFFDFE7EF, // surface-container-high
            0xFFFDFEFF, // surface-bright — cards
            0xFF1B2A38, // on-surface — navy ink
            0xFF5B6B7B, // on-surface-muted
            0xFF29518A, // primary — deep navy from the artwork
            0xFFFFFFFF, // on-primary
            0xFFD8E6F6, // primary-container
            0xFF17395E, // on-primary-container
            0xFFE4EDF6, // secondary-container
            0xFF29455F, // on-secondary-container
            0xFFDCEFF5, // tertiary-container — quiet info
            0xFF174B5A, // on-tertiary-container
            0xFF4C8AAE, // accent-icon — large icons only
            0xFFBA1A1A, // error
            0xFFFFDAD6, // error-container
            0xFF410002, // on-error-container
            0xFFB7C5D3, // outline
            0xFFDCE5ED, // outline-variant
            0xFFCDEAE4, 0xFF124E47, 0xFF2B8C7E, // status ok — cool signal
            0xFFE5EBF1, 0xFF5A6A7A, 0xFF97A7B6, // status neutral
            0xFFFFDAD6, 0xFF410002, 0xFFBA1A1A, // status error
            0x6B15202B, // scrim
            0xFF0C1621, 0xFF16232F, 0xFFDCE8F2, 0xFF7F93A6, 0xFF75B2CA, 0xFFFF9E97
    );

    private static final Palette DARK = new Palette(
            true,
            0xFF0D151D, // surface — deep navy
            0xFF16212C, // surface-container
            0xFF1D2B38, // surface-container-high
            0xFF1A2632, // surface-bright — cards
            0xFFE4ECF4, // on-surface
            0xFF96A7B8, // muted
            0xFF8FC2E8, // primary — pale steel blue
            0xFF0A2A45, // on-primary
            0xFF2A4C6F, // primary-container
            0xFFD7E9FA, // on-primary-container
            0xFF223444, // secondary-container
            0xFFD4E4F2, // on-secondary-container
            0xFF1F3744, // tertiary-container
            0xFFC6E4F1, // on-tertiary-container
            0xFF75B2CA, // accent-icon — the artwork's light blue
            0xFFFFB4AB, // error
            0xFF5C1414, // error-container
            0xFFFFB4AB, // on-error-container
            0xFF4B6072, // outline
            0xFF263542, // outline-variant
            0xFF153B36, 0xFFA6DED4, 0xFF57C0AF, // status ok — cool signal
            0xFF2A3642, 0xFFCFDBE7, 0xFF94A6B7, // status neutral
            0xFF5C1414, 0xFFFFB4AB, 0xFFFF5449, // status error
            0x99000000, // scrim
            0xFF070D13, 0xFF0F1822, 0xFFDCE8F2, 0xFF7F93A6, 0xFF75B2CA, 0xFFFF9E97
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
