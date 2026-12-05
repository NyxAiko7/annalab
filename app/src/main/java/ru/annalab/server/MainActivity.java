package ru.annalab.server;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import ru.annalab.server.data.AppState;
import ru.annalab.server.data.NotificationScheduler;
import ru.annalab.server.data.Notify;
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
import ru.annalab.server.ui.Dialogs;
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
    private static final int REQUEST_PICK_FILE = 7301;
    private static final int REQUEST_CREATE_FILE = 7302;

    private Palette palette;
    private Prefs prefs;
    private Repository repository;
    private FrameLayout root;
    private FrameLayout content;
    private BottomNav nav;
    private TextView brand;
    private TextView overline;
    private LinearLayout serverChip;
    private TextView serverChipLabel;
    private TextView serverChipMeta;
    private View chipDot;
    private Screen[] screens;
    private int current = -1;
    private boolean mainShown;
    private int lastUiMode;
    private String activeSignature;
    private Host.FilePick pendingFilePicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.initFonts(this);
        palette = Palette.get(this);
        prefs = new Prefs(this);
        activeSignature = connectionSignature();
        repository = Repository.get(this);
        repository.configure();
        Notify.ensureChannel(this);
        NotificationScheduler.sync(this);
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
        shell.setBackgroundColor(palette.surface);
        LinearLayout column = Ui.column(this);
        column.setPadding(0, 0, 0, Ui.dp(this, 76));
        shell.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        column.addView(buildHeader());
        column.addView(buildServerBar());

        content = new FrameLayout(this);
        content.setBackgroundColor(palette.surface);
        column.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nav = new BottomNav(this, palette, LABELS, ICONS, index -> switchTo(index, true));
        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        navLp.gravity = Gravity.BOTTOM;
        navLp.leftMargin = Ui.dp(this, 16);
        navLp.rightMargin = Ui.dp(this, 16);
        navLp.bottomMargin = Ui.dp(this, 12);
        shell.addView(nav, navLp);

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
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 9),
                Ui.dp(this, 12), Ui.dp(this, 2));
        header.setMinimumHeight(Ui.dp(this, 58));
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titles = Ui.column(this);
        titles.setGravity(Gravity.CENTER_VERTICAL);
        overline = Ui.text(this, "ANNALAB", 11, palette.muted, true);
        overline.setAllCaps(true);
        overline.setLetterSpacing(0.12f);
        overline.setSingleLine(true);
        overline.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(overline);
        brand = Ui.display(this, LABELS[0], 16, palette.onSurface);
        brand.setSingleLine(true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 2);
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
        AvatarView avatar = new AvatarView(this, palette.outlineVariant,
                palette.surfaceContainerHigh);
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
        avatarBox.setOnClickListener(v -> openSettings());
        header.addView(avatarBox, new LinearLayout.LayoutParams(
                Ui.dp(this, 48), Ui.dp(this, 48)));
        return header;
    }

    /** The server lives in a capsule under the header, like the navigator's stock. */
    private View buildServerBar() {
        serverChip = Ui.row(this);
        serverChip.setBackground(Ui.rippleStroke(palette.surfaceBright,
                Ui.dp(this, 100), palette.outlineVariant,
                Palette.withAlpha(palette.onSurface, 0.07f)));
        serverChip.setPadding(Ui.dp(this, 14), Ui.dp(this, 5),
                Ui.dp(this, 12), Ui.dp(this, 5));
        serverChip.setMinimumHeight(Ui.dp(this, 46));
        serverChip.setClickable(true);
        serverChip.setFocusable(true);
        serverChip.setContentDescription("Переключить сервер");
        serverChip.setOnClickListener(v -> showServerSwitcher());
        chipDot = Ui.dot(this, palette.statusOkDot, 8);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 8), Ui.dp(this, 8));
        dotLp.rightMargin = Ui.dp(this, 10);
        serverChip.addView(chipDot, dotLp);
        serverChipLabel = Ui.text(this, "", 14, palette.onSurface, true);
        serverChipLabel.setSingleLine(true);
        serverChipLabel.setEllipsize(TextUtils.TruncateAt.END);
        serverChipLabel.setMaxWidth(Ui.dp(this, 120));
        serverChip.addView(serverChipLabel);
        serverChipMeta = Ui.mono(this, "", 11, palette.muted, false);
        serverChipMeta.setSingleLine(true);
        serverChipMeta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        metaLp.leftMargin = Ui.dp(this, 9);
        metaLp.rightMargin = Ui.dp(this, 8);
        serverChip.addView(serverChipMeta, metaLp);
        serverChip.addView(Ui.icon(this, R.drawable.chevron, 18, palette.muted));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.leftMargin = Ui.dp(this, 16);
        barLp.rightMargin = Ui.dp(this, 16);
        barLp.bottomMargin = Ui.dp(this, 10);
        serverChip.setLayoutParams(barLp);
        updateHeaderServer();
        return serverChip;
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
        Server server = prefs.activeServer();
        if (overline != null) {
            overline.setText(server != null && server.demo
                    ? "ANNALAB · ДЕМОРЕЖИМ" : "ANNALAB · ПРЯМОЙ КАНАЛ");
        }
        if (serverChipLabel != null) {
            String label = server == null ? "Сервер"
                    : server.demo ? "Деморежим" : server.name;
            serverChipLabel.setText(label);
        }
        if (serverChipMeta != null) {
            serverChipMeta.setText(server == null ? ""
                    : server.demo ? "данные на телефоне" : server.url);
        }
        if (chipDot != null) {
            int tone = server == null ? palette.statusNeutralDot
                    : server.demo ? palette.accentIcon : palette.statusOkDot;
            chipDot.setBackground(Ui.rounded(tone, Ui.dp(this, 100)));
        }
        if (serverChip != null) {
            serverChip.setContentDescription(server == null ? "Переключить сервер"
                    : "Сервер " + server.name + ". Переключить");
        }
    }

    private void showServerSwitcher() {
        final Dialog[] holder = new Dialog[1];
        List<Server> servers = prefs.servers();
        LinearLayout body = Ui.column(this);
        String activeId = prefs.activeServerId();
        for (int i = 0; i < servers.size(); i++) {
            Server server = servers.get(i);
            boolean active = server.id.equals(activeId);
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.rippleStroke(
                    active ? palette.primaryContainer : palette.surfaceContainer,
                    Ui.dp(this, 16),
                    active ? palette.primary : palette.outlineVariant,
                    Palette.withAlpha(palette.onSurface, 0.08f)));
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11),
                    Ui.dp(this, 14), Ui.dp(this, 11));
            row.setMinimumHeight(Ui.dp(this, 58));
            row.setClickable(true);
            row.setFocusable(true);
            row.setContentDescription("Сервер " + server.name);

            LinearLayout col = Ui.column(this);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(col, clp);
            TextView title = Ui.text(this, server.demo ? "Деморежим" : server.name,
                    14, palette.onSurface, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(title);
            TextView detail = Ui.mono(this, server.demo ? "без агента" : server.url,
                    10.5f, palette.muted, false);
            detail.setSingleLine(true);
            detail.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = Ui.dp(this, 3);
            col.addView(detail, dlp);

            if (active) {
                row.addView(Ui.statusChip(this, palette, "Сейчас", "ok"));
            } else {
                row.addView(Ui.icon(this, R.drawable.chevron, 18, palette.muted));
            }
            row.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (active) return;
                repo().selectServer(server.id);
                onServerChanged();
                toast("Сервер: " + (server.demo ? "деморежим" : server.name));
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = Ui.dp(this, 6);
            body.addView(row, rlp);
        }
        if (servers.isEmpty()) {
            body.addView(Ui.text(this, "Серверы ещё не добавлены.", 13,
                    palette.muted, false));
        }
        ScrollView scroll = new ScrollView(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.48f);
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
        };
        scroll.setClipToPadding(false);
        scroll.addView(body);
        holder[0] = Dialogs.show(this, palette, "Быстрое переключение", scroll,
                "Закрыть", "Настройки", false, this::openSettings);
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
    public void pickFile(FilePick callback) {
        pendingFilePicker = callback;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_PICK_FILE);
        } catch (Exception e) {
            pendingFilePicker = null;
            toast("Не нашёл приложение для выбора файлов");
        }
    }

    @Override
    public void createFile(String suggestedName, FilePick callback) {
        pendingFilePicker = callback;
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/octet-stream");
            intent.putExtra(Intent.EXTRA_TITLE, safeFileName(suggestedName));
            startActivityForResult(intent, REQUEST_CREATE_FILE);
        } catch (Exception e) {
            pendingFilePicker = null;
            toast("Не нашёл приложение для сохранения файлов");
        }
    }

    private static String safeFileName(String name) {
        if (name == null) return "annalab-file";
        String value = name;
        int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
        if (slash >= 0) value = value.substring(slash + 1);
        value = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return value.isEmpty() ? "annalab-file" : value;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK_FILE || requestCode == REQUEST_CREATE_FILE) {
            Host.FilePick callback = pendingFilePicker;
            pendingFilePicker = null;
            Uri uri = resultCode == RESULT_OK && data != null ? data.getData() : null;
            if (callback != null) callback.onFile(uri);
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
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
