package ru.annalab.server;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import ru.annalab.server.data.AppState;
import ru.annalab.server.data.Prefs;
import ru.annalab.server.data.Repository;
import ru.annalab.server.data.Server;
import ru.annalab.server.screens.ConsoleScreen;
import ru.annalab.server.screens.DashboardScreen;
import ru.annalab.server.screens.FilesScreen;
import ru.annalab.server.screens.Host;
import ru.annalab.server.screens.OnboardingView;
import ru.annalab.server.screens.Screen;
import ru.annalab.server.screens.ServicesScreen;
import ru.annalab.server.screens.SettingsScreen;
import ru.annalab.server.ui.AvatarView;
import ru.annalab.server.ui.BottomNav;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;

public final class MainActivity extends Activity implements Host {
    private static final String[] LABELS = {
            "Обзор", "Службы", "Файлы", "Консоль", "Настройки"
    };
    private static final int[] ICONS = {
            R.drawable.dashboard, R.drawable.services, R.drawable.files,
            R.drawable.terminal, R.drawable.settings
    };

    private Palette palette;
    private Prefs prefs;
    private Repository repository;
    private FrameLayout root;
    private FrameLayout content;
    private BottomNav nav;
    private TextView brand;
    private TextView overline;
    private Screen[] screens;
    private int current = -1;
    private boolean mainShown;
    private int lastUiMode;
    private String activeSignature;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        palette = Palette.get(this);
        prefs = new Prefs(this);
        activeSignature = connectionSignature();
        repository = Repository.get(this);
        repository.configure();
        lastUiMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;

        setupWindow();

        root = new FrameLayout(this);
        root.setBackgroundColor(palette.surface);
        root.setFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                top = bars.top;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = Math.max(0, insets.getSystemWindowInsetBottom());
            }
            v.setPadding(0, top, 0, bottom);
            return insets;
        });
        setContentView(root);

        if (prefs.onboarded()) {
            showMain();
        } else {
            displayOnboarding();
        }
        root.requestApplyInsets();
    }

    private void setupWindow() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        applySystemBarIcons();
    }

    private void applySystemBarIcons() {
        Window window = getWindow();
        View decor = window.getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(palette.dark ? 0 : mask, mask);
            }
        }
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (Build.VERSION.SDK_INT < 30 && !palette.dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void showMain() {
        showMain(prefs.lastTab());
    }

    private void showMain(int startTab) {
        mainShown = true;
        screens = new Screen[5];
        current = -1;
        root.removeAllViews();

        FrameLayout shell = new FrameLayout(this);
        LinearLayout column = Ui.column(this);
        shell.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        column.addView(buildHeader());
        column.addView(Ui.divider(this, palette));

        content = new FrameLayout(this);
        content.setBackgroundColor(palette.surface);
        column.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View navDivider = new View(this);
        navDivider.setBackgroundColor(palette.outlineVariant);
        column.addView(navDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1))));

        nav = new BottomNav(this, palette, LABELS, ICONS, index -> switchTo(index, true));
        column.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(shell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applySystemBarIcons();
        root.requestApplyInsets();

        int start = Math.max(0, Math.min(4, startTab));
        nav.select(start, false);
        switchTo(start, false);
    }

    private View buildHeader() {
        LinearLayout header = Ui.row(this);
        header.setBackgroundColor(palette.surface);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        header.setMinimumHeight(Ui.dp(this, 64));
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titles = Ui.column(this);
        titles.setGravity(Gravity.CENTER_VERTICAL);
        overline = Ui.text(this, "ANNALAB", 10, palette.muted, true);
        overline.setLetterSpacing(0.14f);
        overline.setSingleLine(true);
        overline.setEllipsize(TextUtils.TruncateAt.END);
        updateHeaderServer();
        titles.addView(overline);
        brand = Ui.text(this, LABELS[0], 18, palette.onSurface, true);
        brand.setSingleLine(true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 1);
        titles.addView(brand, blp);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(titles, tlp);

        FrameLayout avatarBox = new FrameLayout(this);
        avatarBox.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 100),
                Palette.withAlpha(palette.onSurface, 0.08f)));
        avatarBox.setClickable(true);
        avatarBox.setFocusable(true);
        avatarBox.setContentDescription("Настройки сервера");
        AvatarView avatar = new AvatarView(this, palette.primary, palette.surfaceContainer);
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        avatarBox.setOnClickListener(v -> openSettings());
        header.addView(avatarBox, new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44)));
        return header;
    }

    private void switchTo(int index, boolean animate) {
        if (screens == null || index < 0 || index >= screens.length) return;
        if (current == index && screens[index] != null) {
            screens[index].refresh();
            return;
        }
        current = index;
        prefs.setLastTab(index);
        if (nav != null) nav.select(index, false);
        if (content == null) return;
        if (screens[index] == null) screens[index] = createScreen(index);
        View view = screens[index].view();
        content.removeAllViews();
        content.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setBrand(LABELS[index]);
        if (animate) Ui.animateIn(view);
        screens[index].refresh();
    }

    private Screen createScreen(int index) {
        switch (index) {
            case 1:
                return new ServicesScreen(this);
            case 2:
                return new FilesScreen(this);
            case 3:
                return new ConsoleScreen(this);
            case 4:
                return new SettingsScreen(this);
            default:
                return new DashboardScreen(this);
        }
    }

    private void setBrand(String label) {
        if (brand == null) return;
        if (label.contentEquals(brand.getText())) return;
        if (Build.VERSION.SDK_INT >= 26
                && !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            brand.setText(label);
            return;
        }
        brand.animate().cancel();
        brand.animate().alpha(0f).translationY(-Ui.dp(this, 4)).setDuration(110)
                .withEndAction(() -> {
                    brand.setText(label);
                    brand.setTranslationY(Ui.dp(this, 6));
                    brand.animate().alpha(1f).translationY(0f).setDuration(210).start();
                }).start();
    }

    private void displayOnboarding() {
        mainShown = false;
        screens = null;
        nav = null;
        current = -1;
        brand = null;
        overline = null;
        prefs.setLastTab(0);
        root.removeAllViews();
        OnboardingView onboarding = new OnboardingView(this);
        root.addView(onboarding.view(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applySystemBarIcons();
        root.requestApplyInsets();
    }

    @Override
    public void onConnected() {
        prefs.setOnboarded(true);
        prefs.setLastTab(0);
        activeSignature = connectionSignature();
        AppState.clearConsole();
        prefs.setFilesPath("/");
        repository.configure();
        showMain(0);
    }

    @Override
    public void onServerChanged() {
        String signature = connectionSignature();
        if (!signature.equals(activeSignature)) {
            activeSignature = signature;
            AppState.clearConsole();
            prefs.setFilesPath("/");
        }
        repository.configure();
        updateHeaderServer();
        int tab = current;
        screens = new Screen[5];
        current = -1;
        if (mainShown) {
            if (tab == 4) {
                switchTo(4, false);
            } else {
                prefs.setLastTab(0);
                if (nav != null) nav.select(0, false);
                switchTo(0, true);
            }
        }
        applySystemBarIcons();
    }

    private String connectionSignature() {
        Server server = prefs.activeServer();
        if (server == null) return "";
        return server.id + "|" + server.demo + "|" + server.url;
    }

    private void updateHeaderServer() {
        if (overline == null) return;
        Server server = prefs.activeServer();
        String label = server == null ? "ANNALAB"
                : server.demo ? "ДЕМОРЕЖИМ" : server.name.toUpperCase();
        overline.setText(label);
    }

    @Override
    public void onThemeChanged() {
        prefs.setLastTab(Math.max(0, current));
        recreate();
    }

    @Override
    public void navigate(int index) {
        switchTo(index, true);
    }

    @Override
    public void openSettings() {
        switchTo(4, true);
    }

    @Override
    public void showOnboarding() {
        displayOnboarding();
    }

    @Override
    public void toast(String message) {
        Ui.toast(this, palette, message);
    }

    @Override
    public void onBackPressed() {
        if (!mainShown) {
            super.onBackPressed();
            return;
        }
        if (screens != null && current >= 0 && current < screens.length
                && screens[current] != null && screens[current].onBack()) {
            return;
        }
        if (current != 0) {
            switchTo(0, true);
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int mode = newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (Prefs.THEME_SYSTEM.equals(prefs.theme()) && mode != lastUiMode) {
            recreate();
        }
    }

    @Override
    public Palette palette() {
        return palette;
    }

    @Override
    public Repository repo() {
        return repository;
    }

    @Override
    public Prefs prefs() {
        return prefs;
    }

    @Override
    public Activity activity() {
        return this;
    }

    @Override
    public List<AppState.ConsoleEntry> console() {
        return AppState.CONSOLE;
    }

    @Override
    public View view() {
        return root;
    }
}
