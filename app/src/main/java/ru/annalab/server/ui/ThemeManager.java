package ru.annalab.server.ui;

import android.content.Context;
import android.content.res.Configuration;

import ru.annalab.server.data.Prefs;

public final class ThemeManager {
    private ThemeManager() {
    }

    public static boolean isDark(Context context) {
        String theme = new Prefs(context).theme();
        if (Prefs.THEME_DARK.equals(theme)) return true;
        if (Prefs.THEME_LIGHT.equals(theme)) return false;
        int mode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String themeLabel(String theme) {
        if (Prefs.THEME_LIGHT.equals(theme)) return "Светлая";
        if (Prefs.THEME_DARK.equals(theme)) return "Тёмная";
        return "Система";
    }
}
