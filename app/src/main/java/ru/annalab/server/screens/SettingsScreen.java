package ru.annalab.server.screens;

import android.Manifest;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

import ru.annalab.server.R;
import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.NotificationScheduler;
import ru.annalab.server.data.Notify;
import ru.annalab.server.data.Prefs;
import ru.annalab.server.data.Repository;
import ru.annalab.server.data.Server;
import ru.annalab.server.ui.AvatarView;
import ru.annalab.server.ui.Dialogs;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;
import ru.annalab.server.util.Format;

public final class SettingsScreen extends BaseScreen {
    private final Ui.PillEditText name;
    private final Ui.PillEditText address;
    private final Ui.PillEditText token;
    private final LinearLayout messages;
    private final Ui.UiButton testButton;
    private final Ui.UiButton saveButton;
    private final TextView statusLine;
    private final TextView tokenToggle;
    private TextView updateStatus;
    private Ui.UiButton updateButton;
    private View updateProgress;
    private Switch demoSwitch;
    private Switch notificationsSwitch;
    private boolean demo;
    private boolean testing;
    private boolean tokenVisible;
    private boolean checkingUpdate;

    public SettingsScreen(Host host) {
        super(host);
        demo = host.prefs().demo();
        name = Ui.input(context, palette, "Например, Домашний сервер", false);
        name.setText(host.prefs().serverName());
        address = Ui.input(context, palette, "http://192.168.1.10:8787", true);
        address.setText(host.prefs().url());
        token = Ui.input(context, palette, "Токен доступа", true);
        token.setText(host.prefs().token());
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setTransformationMethod(PasswordTransformationMethod.getInstance());
        messages = Ui.column(context);
        messages.setVisibility(View.GONE);
        tokenToggle = Ui.text(context, "Показать", 12, palette.primary, true);
        tokenToggle.setPadding(Ui.dp(context, 8), Ui.dp(context, 6),
                Ui.dp(context, 8), Ui.dp(context, 6));
        tokenToggle.setMinHeight(Ui.dp(context, 44));
        tokenToggle.setGravity(Gravity.CENTER);
        tokenToggle.setClickable(true);
        tokenToggle.setFocusable(true);
        tokenToggle.setOnClickListener(v -> toggleToken());
        testButton = Ui.button(context, palette, "Проверить", Ui.TONAL);
        saveButton = Ui.button(context, palette, "Сохранить", Ui.FILLED);
        statusLine = Ui.mono(context, statusText(), 10.5f, palette.muted, false);
        address.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (!demo) statusLine.setText(statusText());
            }
        });
        build();
        applyDemoState();
    }

    private void build() {
        clear();
        add(profile(), 2);
        add(serversCard(), 16);
        add(connection(), 16);
        add(appearance(), 16);
        add(notifications(), 16);
        add(about(), 16);
        add(footer(), 20);
    }

    private void cardHeader(LinearLayout card, String title, String hint) {
        card.addView(Ui.title(context, palette, title));
        if (!TextUtils.isEmpty(hint)) {
            TextView h = Ui.text(context, hint, 12.5f, palette.muted, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(context, 3);
            card.addView(h, lp);
        }
    }

    private void checkUpdate() {
        if (checkingUpdate) return;
        checkingUpdate = true;
        updateButton.setEnabled(false);
        updateButton.animate().alpha(0.6f).setDuration(180).start();
        updateProgress.setVisibility(View.VISIBLE);
        updateProgress.setAlpha(0f);
        updateProgress.animate().alpha(1f).setDuration(180).start();
        updateStatus.setVisibility(View.VISIBLE);
        updateStatus.setTextColor(palette.muted);
        updateStatus.setText("Проверяю обновление…");
        Ui.animateIn(updateStatus);

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.github.com/repos/NyxAiko7/annalab/releases/latest");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "Annalab/" + currentVersionName());
                int code = conn.getResponseCode();
                BufferedReader br = new BufferedReader(new InputStreamReader(
                        code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                if (code < 200 || code >= 300) {
                    throw new RuntimeException("HTTP " + code);
                }
                JSONObject json = new JSONObject(sb.toString());
                String tag = json.optString("tag_name", "");
                String latest = tag.startsWith("v") ? tag.substring(1) : tag;
                String page = json.optString("html_url", "https://github.com/NyxAiko7/annalab/releases/latest");
                String apkUrl = "";
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String name = a.optString("name", "");
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                final String fLatest = latest;
                final String fPage = page;
                final String fApkUrl = apkUrl;
                host.activity().runOnUiThread(() -> showUpdateResult(fLatest, fPage, fApkUrl));
            } catch (Exception e) {
                final String msg = e.getMessage();
                host.activity().runOnUiThread(() -> {
                    checkingUpdate = false;
                    updateButton.setEnabled(true);
                    updateButton.animate().alpha(1f).setDuration(180).start();
                    updateProgress.animate().alpha(0f).setDuration(150).withEndAction(() -> updateProgress.setVisibility(View.GONE)).start();
                    updateStatus.setTextColor(palette.statusErrorFg);
                    updateStatus.setText("Не удалось проверить: " + (msg == null ? "ошибка сети" : msg));
                    Ui.animateIn(updateStatus);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void showUpdateResult(String latest, String pageUrl, String apkUrl) {
        checkingUpdate = false;
        updateButton.setEnabled(true);
        updateButton.animate().alpha(1f).setDuration(180).start();
        updateProgress.animate().alpha(0f).setDuration(150).withEndAction(() -> updateProgress.setVisibility(View.GONE)).start();
        String current = currentVersionName();
        if (latest.isEmpty()) {
            updateStatus.setTextColor(palette.statusErrorFg);
            updateStatus.setText("Не удалось определить версию релиза.");
            Ui.animateIn(updateStatus);
            return;
        }
        if (isNewerVersion(latest, current)) {
            updateStatus.setTextColor(palette.statusOkFg);
            updateStatus.setText("Доступна версия " + latest + " (у вас " + current + ")");
            Ui.animateIn(updateStatus);
            final String fApkUrl = apkUrl;
            final String fLatest = latest;
            final String fPage = pageUrl;
            Dialogs.confirm(host.activity(), palette, "Доступно обновление",
                    "Новая версия " + fLatest + " доступна на GitHub.\n\nТекущая: " + current,
                    "Позже", "Скачать", false, () -> downloadUpdate(fApkUrl, fLatest, fPage));
        } else {
            updateStatus.setTextColor(palette.muted);
            updateStatus.setText("У вас последняя версия (" + current + ")");
            Ui.animateIn(updateStatus);
            host.toast("Обновлений нет");
        }
    }

    private void downloadUpdate(String apkUrl, String version, String pageUrl) {
        if (apkUrl == null || apkUrl.isEmpty()) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl));
            host.activity().startActivity(i);
            return;
        }
        try {
            DownloadManager dm = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) {
                host.activity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl)));
                return;
            }
            Uri uri = Uri.parse(apkUrl);
            DownloadManager.Request req = new DownloadManager.Request(uri);
            req.setTitle("Annalab " + version);
            req.setDescription("Загрузка обновления");
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Annalab-" + version + ".apk");
            final long id = dm.enqueue(req);
            updateStatus.setVisibility(View.VISIBLE);
            updateProgress.setVisibility(View.VISIBLE);
            updateProgress.setAlpha(1f);
            updateStatus.setTextColor(palette.muted);
            updateStatus.setText("Скачиваю Annalab " + version + "…");
            Ui.animateIn(updateStatus);
            host.toast("Загрузка началась");

            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    long doneId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                    if (doneId != id) return;
                    try { context.unregisterReceiver(this); } catch (Exception ignored) {}
                    installDownloadedApk(dm, id, pageUrl);
                }
            };
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
            }
        } catch (Exception e) {
            updateProgress.animate().alpha(0f).setDuration(150).withEndAction(() -> updateProgress.setVisibility(View.GONE)).start();
            updateStatus.setTextColor(palette.statusErrorFg);
            updateStatus.setText("Не удалось скачать: " + e.getMessage());
            Ui.animateIn(updateStatus);
            try {
                host.activity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl)));
            } catch (Exception ignored) {}
        }
    }

    private void installDownloadedApk(DownloadManager dm, long id, String pageUrl) {
        try {
            Uri uri = dm.getUriForDownloadedFile(id);
            if (uri == null) {
                // fallback: query local uri
                DownloadManager.Query q = new DownloadManager.Query();
                q.setFilterById(id);
                Cursor c = dm.query(q);
                if (c != null) {
                    try {
                        if (c.moveToFirst()) {
                            int col = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                            if (col >= 0) {
                                String local = c.getString(col);
                                if (local != null) uri = Uri.parse(local);
                            }
                        }
                    } finally {
                        c.close();
                    }
                }
            }
            if (uri == null) {
                host.activity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl)));
                return;
            }
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.activity().startActivity(install);
            updateProgress.animate().alpha(0f).setDuration(150).withEndAction(() -> updateProgress.setVisibility(View.GONE)).start();
            updateStatus.setTextColor(palette.statusOkFg);
            updateStatus.setText("Загрузка завершена. Подтвердите установку.");
            Ui.animateIn(updateStatus);
        } catch (Exception e) {
            updateStatus.setTextColor(palette.statusErrorFg);
            updateStatus.setText("Скачано, но не удалось открыть установщик.");
            try {
                host.activity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl)));
            } catch (Exception ignored) {}
        }
    }

    private String currentVersionName() {
        try {
            PackageInfo p = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return p.versionName == null ? "1.4.0" : p.versionName;
        } catch (Exception e) {
            return "1.4.0";
        }
    }

    private boolean isNewerVersion(String latest, String current) {
        try {
            String[] a = latest.split("\\.");
            String[] b = current.split("\\.");
            int len = Math.max(a.length, b.length);
            for (int i = 0; i < len; i++) {
                int av = i < a.length ? parseIntSafe(a[i]) : 0;
                int bv = i < b.length ? parseIntSafe(b[i]) : 0;
                if (av > bv) return true;
                if (av < bv) return false;
            }
            return false;
        } catch (Exception e) {
            return !latest.equals(current);
        }
    }

    private int parseIntSafe(String s) {
        try {
            StringBuilder n = new StringBuilder();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c >= '0' && c <= '9') n.append(c);
                else break;
            }
            if (n.length() == 0) return 0;
            return Integer.parseInt(n.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    private View profile() {
        LinearLayout card = Ui.card(context, palette);
        LinearLayout row = Ui.row(context);
        AvatarView avatar = new AvatarView(context, palette.outlineVariant,
                palette.surfaceContainerHigh);
        avatar.setContentDescription("Аватар приложения");
        row.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dp(context, 60), Ui.dp(context, 60)));
        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(context, 14);
        row.addView(col, clp);
        TextView name = Ui.display(context, "Annalab", 24, palette.onSurface);
        col.addView(name);
        TextView hint = Ui.text(context, "Пульт для сервера", 13, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 3);
        col.addView(hint, hlp);
        TextView version = Ui.mono(context, "версия " + currentVersionName(), 11,
                palette.muted, false);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(context, 7);
        col.addView(version, vlp);
        Server active = host.prefs().activeServer();
        boolean configured = active != null;
        String tone = demo ? "neutral" : configured ? "ok" : "neutral";
        String chip = demo ? "Демо" : configured ? "Настроен" : "Не настроен";
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.leftMargin = Ui.dp(context, 8);
        row.addView(Ui.statusChip(context, palette, chip, tone), chipLp);
        card.addView(row);
        return card;
    }

    private View serversCard() {
        LinearLayout card = Ui.card(context, palette);
        cardHeader(card, "Серверы", "Активный сервер получает запросы");
        List<Server> servers = host.prefs().servers();
        if (servers.isEmpty()) {
            TextView empty = Ui.text(context, "Пока нет серверов. Добавь первый.",
                    13, palette.muted, false);
            addSpaced(card, empty, 14);
        } else {
            for (int i = 0; i < servers.size(); i++) {
                addSpaced(card, serverRow(servers.get(i)), i == 0 ? 14 : 8);
            }
            TextView hint = Ui.hint(context, palette,
                    "Нажми на сервер, чтобы сделать его активным.");
            addSpaced(card, hint, 12);
        }
        Ui.UiButton add = Ui.button(context, palette, "Добавить сервер", Ui.TONAL);
        add.setOnClickListener(v -> showServerForm());
        addSpaced(card, add, 14);
        return card;
    }

    private View serverRow(Server server) {
        boolean active = server.id.equals(host.prefs().activeServerId());
        LinearLayout row = Ui.row(context);
        int bg = active ? palette.primaryContainer : palette.surfaceContainer;
        int stroke = active ? palette.primary : palette.outlineVariant;
        row.setBackground(Ui.rippleStroke(bg, Ui.dp(context, 16), stroke,
                Palette.withAlpha(palette.onSurface, 0.08f)));
        row.setPadding(Ui.dp(context, 14), Ui.dp(context, 11),
                Ui.dp(context, 4), Ui.dp(context, 11));
        row.setMinimumHeight(Ui.dp(context, 60));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription("Сервер " + server.name);
        row.setOnClickListener(v -> selectServer(server));

        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);

        LinearLayout titleRow = Ui.row(context);
        TextView title = Ui.text(context, server.name, 14, palette.onSurface, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleRow.addView(title, tlp);
        if (active) {
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.leftMargin = Ui.dp(context, 8);
            titleRow.addView(Ui.statusChip(context, palette, "Активен", "ok"), chipLp);
        }
        col.addView(titleRow);

        TextView detail = Ui.mono(context,
                server.demo ? "деморежим · без агента" : server.url,
                11, palette.muted, false);
        detail.setSingleLine(true);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(context, 3);
        col.addView(detail, dlp);

        FrameLayout delete = Ui.iconButton(context, palette, R.drawable.trash,
                "Удалить сервер", Ui.GHOST);
        delete.setOnClickListener(v -> confirmDeleteServer(server));
        LinearLayout.LayoutParams deleteLp = new LinearLayout.LayoutParams(
                Ui.dp(context, 44), Ui.dp(context, 44));
        deleteLp.leftMargin = Ui.dp(context, 8);
        row.addView(delete, deleteLp);
        return row;
    }

    private void selectServer(Server server) {
        if (server.id.equals(host.prefs().activeServerId())) return;
        host.repo().selectServer(server.id);
        host.toast("Активный сервер: " + server.name);
        host.onServerChanged();
    }

    private void confirmDeleteServer(Server server) {
        Dialogs.confirm(host.activity(), palette, "Удалить сервер?",
                "«" + server.name + "» и его токен исчезнут с телефона. "
                        + "На сервере ничего не изменится.",
                "Отмена", "Удалить", true, () -> {
                    host.repo().removeServer(server.id);
                    host.toast("Сервер удалён");
                    if (host.prefs().servers().isEmpty()) {
                        host.showOnboarding();
                    } else {
                        host.onServerChanged();
                    }
                });
    }

    private View connection() {
        LinearLayout card = Ui.card(context, palette);
        cardHeader(card, "Подключение",
                "Название, адрес агента и токен активного сервера. "
                        + "Всё хранится только на телефоне.");

        addSpaced(card, field("Название", name), 16);
        addSpaced(card, field("Адрес", address), 14);

        LinearLayout tokenLabel = Ui.row(context);
        TextView tl = Ui.overline(context, palette, "Токен");
        LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tokenLabel.addView(tl, tllp);
        tokenLabel.addView(tokenToggle);
        LinearLayout.LayoutParams tklp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tklp.topMargin = Ui.dp(context, 14);
        card.addView(tokenLabel, tklp);
        LinearLayout.LayoutParams inputlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputlp.topMargin = Ui.dp(context, 6);
        card.addView(token, inputlp);

        addSpaced(card, switchRow(), 14);
        addSpaced(card, statusLine, 10);

        LinearLayout buttons = Ui.row(context);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(context, 14);
        card.addView(buttons, blp);
        testButton.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(context, 44), 1f));
        testButton.setOnClickListener(v -> test());
        buttons.addView(testButton);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(context, 44), 1f);
        slp.leftMargin = Ui.dp(context, 8);
        saveButton.setLayoutParams(slp);
        saveButton.setOnClickListener(v -> save());
        buttons.addView(saveButton);

        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(context, 12);
        card.addView(messages, mlp);
        return card;
    }

    private void addSpaced(LinearLayout parent, View child, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(context, topDp);
        parent.addView(child, lp);
    }

    private View field(String label, View control) {
        LinearLayout f = Ui.column(context);
        TextView l = Ui.overline(context, palette, label);
        f.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(context, 7);
        f.addView(control, lp);
        return f;
    }

    private View switchRow() {
        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(Ui.dp(context, 44));
        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);
        col.addView(Ui.text(context, "Деморежим", 14, palette.onSurface, true));
        TextView hint = Ui.text(context, "Показать приложение без агента", 12,
                palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 2);
        col.addView(hint, hlp);

        demoSwitch = new Switch(context);
        styleSwitch(demoSwitch);
        demoSwitch.setChecked(demo);
        demoSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            demo = checked;
            applyDemoState();
            statusLine.setText(statusText());
        });
        row.addView(demoSwitch);
        return row;
    }

    private void applyDemoState() {
        boolean enabled = !demo;
        address.setEnabled(enabled);
        token.setEnabled(enabled);
        tokenToggle.setEnabled(enabled);
        address.setAlpha(enabled ? 1f : 0.38f);
        token.setAlpha(enabled ? 1f : 0.38f);
        tokenToggle.setAlpha(enabled ? 1f : 0.38f);
    }

    private void styleSwitch(Switch sw) {
        sw.setShowText(false);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{palette.primary, palette.muted}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Palette.withAlpha(palette.primary, 0.55f),
                        Palette.withAlpha(palette.outline, 0.45f)}));
    }

    private View appearance() {
        LinearLayout card = Ui.card(context, palette);
        cardHeader(card, "Оформление", "Тема приложения");
        String theme = host.prefs().theme();
        int selected = Prefs.THEME_LIGHT.equals(theme) ? 1
                : Prefs.THEME_DARK.equals(theme) ? 2 : 0;
        Ui.Segmented seg = Ui.segmented(context, palette,
                new String[]{"Система", "Светлая", "Тёмная"}, selected, index -> {
                    host.prefs().setTheme(index == 1 ? Prefs.THEME_LIGHT
                            : index == 2 ? Prefs.THEME_DARK : Prefs.THEME_SYSTEM);
                    host.onThemeChanged();
                });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(context, 10);
        card.addView(seg, slp);
        return card;
    }

    private View notifications() {
        LinearLayout card = Ui.card(context, palette);
        cardHeader(card, "Уведомления",
                "Проверяю все серверы каждые 15 минут: недоступность, остановленные "
                        + "службы, заполнение диска и памяти. Деморежим пропускается.");

        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(Ui.dp(context, 44));
        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);
        col.addView(Ui.text(context, "Уведомления", 14, palette.onSurface, true));
        TextView hint = Ui.text(context, "События приходят, даже когда приложение закрыто",
                12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 2);
        col.addView(hint, hlp);

        notificationsSwitch = new Switch(context);
        styleSwitch(notificationsSwitch);
        notificationsSwitch.setChecked(host.prefs().notificationsEnabled());
        notificationsSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            host.prefs().setNotificationsEnabled(checked);
            NotificationScheduler.sync(context);
            if (checked) {
                NotificationScheduler.checkSoon(context);
                requestNotificationPermission();
                host.toast("Уведомления включены");
            } else {
                host.toast("Уведомления выключены");
            }
        });
        row.addView(notificationsSwitch);
        addSpaced(card, row, 16);

        Ui.UiButton test = Ui.button(context, palette, "Тестовое уведомление", Ui.TONAL);
        test.setOnClickListener(v -> {
            if (!Notify.allowed(context)) {
                requestNotificationPermission();
                host.toast("Разреши уведомления в системе");
                return;
            }
            Notify.show(context, "annalab-test", 7302, "Annalab",
                    "Уведомления работают. События сервера появятся здесь.");
            host.toast("Уведомление отправлено");
        });
        addSpaced(card, test, 12);
        return card;
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) return;
        host.activity().requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7305);
    }

    private View about() {
        LinearLayout card = Ui.card(context, palette);
        cardHeader(card, "О приложении", "Версия, связь и обновления");
        int count = host.prefs().servers().size();
        addSpaced(card, row("Версия", currentVersionName()), 16);
        aboutDivider(card);
        addSpaced(card, row("Серверов", count + " "
                + Format.plural(count, "сервер", "сервера", "серверов")), 9);
        aboutDivider(card);
        addSpaced(card, row("Связь", host.repo().demo() ? "деморежим" : "напрямую"), 9);
        aboutDivider(card);
        View gh = row("GitHub", "NyxAiko7/annalab");
        gh.setClickable(true);
        gh.setFocusable(true);
        gh.setPadding(Ui.dp(context, 6), 0, Ui.dp(context, 6), 0);
        gh.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(context, 8),
                Palette.withAlpha(palette.onSurface, 0.08f)));
        gh.setOnClickListener(v -> {
            try {
                host.activity().startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/NyxAiko7/annalab")));
            } catch (Exception e) {
                host.toast("Не удалось открыть ссылку");
            }
        });
        addSpaced(card, gh, 6);
        TextView hint = Ui.text(context,
                "Annalab обращается только к твоим серверам. Токены не уходят никуда ещё.",
                11, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 12);
        card.addView(hint, hlp);

        LinearLayout updateRow = Ui.row(context);
        LinearLayout.LayoutParams urLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        urLp.topMargin = Ui.dp(context, 12);
        updateProgress = Ui.progress(context, palette);
        updateProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                Ui.dp(context, 16), Ui.dp(context, 16));
        pLp.rightMargin = Ui.dp(context, 8);
        updateRow.addView(updateProgress, pLp);
        updateStatus = Ui.mono(context, "", 10.5f, palette.muted, false);
        updateStatus.setVisibility(View.GONE);
        updateRow.addView(updateStatus, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(updateRow, urLp);

        updateButton = Ui.button(context, palette, "Проверить обновление", Ui.TONAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(context, 10);
        updateButton.setOnClickListener(v -> checkUpdate());
        card.addView(updateButton, blp);
        return card;
    }

    private void aboutDivider(LinearLayout card) {
        View divider = Ui.divider(context, palette);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 1));
        lp.topMargin = Ui.dp(context, 8);
        card.addView(divider, lp);
    }

    private View row(String label, String value) {
        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(Ui.dp(context, 32));
        TextView l = Ui.text(context, label, 12.5f, palette.muted, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(l, llp);
        TextView v = Ui.mono(context, value, 11, palette.onSurface, true);
        row.addView(v);
        return row;
    }

    private View footer() {
        TextView footer = Ui.text(context, "Сделано для домашнего сервера", 12,
                palette.muted, false);
        footer.setGravity(Gravity.CENTER);
        return footer;
    }

    private void toggleToken() {
        tokenVisible = !tokenVisible;
        token.setTransformationMethod(tokenVisible
                ? HideReturnsTransformationMethod.getInstance()
                : PasswordTransformationMethod.getInstance());
        token.setSelection(token.getText().length());
        tokenToggle.setText(tokenVisible ? "Скрыть" : "Показать");
    }

    private String statusText() {
        if (demo) return "Сейчас: деморежим, данные на телефоне";
        String url = Prefs.normalizeUrl(address == null ? "" : address.getText().toString());
        return url.isEmpty() ? "Сейчас: сервер не настроен" : "Сейчас: " + url;
    }

    private void test() {
        if (testing) return;
        String url = Prefs.normalizeUrl(address.getText().toString());
        if (url.isEmpty()) {
            address.setInvalid(true);
            showError("Укажи адрес сервера.", "CFG-01");
            return;
        }
        address.setInvalid(false);
        testing = true;
        testButton.setEnabled(false);
        testButton.setText("Проверяем…");
        showMessage(null);
        host.repo().testConnection(url, token.getText().toString(),
                new Repository.Callback<Models.ServerStatus>() {
                    @Override
                    public void ok(Models.ServerStatus value) {
                        testing = false;
                        testButton.setEnabled(true);
                        testButton.setText("Проверить");
                        showInfo("Сервер ответил: " + value.name);
                    }

                    @Override
                    public void error(ApiClient.ApiException e) {
                        testing = false;
                        testButton.setEnabled(true);
                        testButton.setText("Проверить");
                        showError(e.getMessage(), e.code);
                    }
                });
    }

    private void save() {
        String url = Prefs.normalizeUrl(address.getText().toString());
        if (url.isEmpty() && !demo) {
            address.setInvalid(true);
            showError("Укажи адрес сервера или включи деморежим.", "CFG-01");
            return;
        }
        address.setInvalid(false);
        host.repo().updateActiveConnection(name.getText().toString(), url,
                token.getText().toString(), demo);
        host.toast("Сохранено");
        host.onServerChanged();
    }

    private void showServerForm() {
        LinearLayout body = Ui.column(context);
        Ui.PillEditText formName = Ui.input(context, palette,
                "Например, Домашний сервер", false);
        Ui.PillEditText formUrl = Ui.input(context, palette,
                "http://192.168.1.10:8787", true);
        Ui.PillEditText formToken = Ui.input(context, palette,
                "Токен доступа", false);
        formToken.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        formToken.setTransformationMethod(PasswordTransformationMethod.getInstance());

        LinearLayout error = Ui.column(context);
        error.setVisibility(View.GONE);

        Switch formDemo = new Switch(context);
        styleSwitch(formDemo);
        formDemo.setOnCheckedChangeListener((buttonView, checked) -> {
            formUrl.setEnabled(!checked);
            formToken.setEnabled(!checked);
            formUrl.setAlpha(checked ? 0.38f : 1f);
            formToken.setAlpha(checked ? 0.38f : 1f);
        });

        LinearLayout demoRow = Ui.row(context);
        demoRow.setMinimumHeight(Ui.dp(context, 44));
        LinearLayout demoCol = Ui.column(context);
        LinearLayout.LayoutParams dclp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        demoRow.addView(demoCol, dclp);
        demoCol.addView(Ui.text(context, "Деморежим", 14, palette.onSurface, true));
        TextView demoHint = Ui.text(context, "Сервер без агента, данные на телефоне",
                12, palette.muted, false);
        LinearLayout.LayoutParams dhlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dhlp.topMargin = Ui.dp(context, 2);
        demoCol.addView(demoHint, dhlp);
        demoRow.addView(formDemo);

        addSpaced(body, field("Название", formName), 0);
        addSpaced(body, field("Адрес", formUrl), 12);
        addSpaced(body, field("Токен", formToken), 12);
        addSpaced(body, demoRow, 10);
        addSpaced(body, error, 10);

        Dialogs.form(host.activity(), palette, "Новый сервер", body,
                "Отмена", "Добавить", false, () -> {
                    String value = formName.getText().toString().trim();
                    String url = Prefs.normalizeUrl(formUrl.getText().toString());
                    boolean isDemo = formDemo.isChecked();
                    if (!isDemo && url.isEmpty()) {
                        formUrl.setInvalid(true);
                        showFormError(error, "Укажи адрес сервера или включи деморежим.",
                                "CFG-01");
                        return false;
                    }
                    formUrl.setInvalid(false);
                    host.repo().addServer(value, url,
                            formToken.getText().toString(), isDemo);
                    host.toast("Сервер добавлен");
                    host.onServerChanged();
                    return true;
                });
    }

    private void showFormError(LinearLayout box, String message, String code) {
        box.removeAllViews();
        box.setVisibility(View.VISIBLE);
        box.addView(Ui.notice(context, palette, message, code, false, null, null));
    }

    private void showError(String message, String code) {
        showMessage(Ui.notice(context, palette, message, code, false, null, null));
    }

    private void showInfo(String message) {
        showMessage(Ui.notice(context, palette, message, null, true, null, null));
    }

    private void showMessage(View view) {
        messages.removeAllViews();
        if (view == null) {
            messages.setVisibility(View.GONE);
            return;
        }
        messages.setVisibility(View.VISIBLE);
        messages.addView(view);
    }

    @Override
    public void refresh() {
        Server active = host.prefs().activeServer();
        if (active != null) {
            demo = active.demo;
            if (!name.hasFocus()) name.setText(active.name);
            if (!address.hasFocus()) address.setText(active.url);
            if (!token.hasFocus()) token.setText(active.token);
            if (demoSwitch != null && demoSwitch.isChecked() != demo) {
                demoSwitch.setChecked(demo);
            }
            applyDemoState();
        }
        statusLine.setText(statusText());
    }

    @Override
    public boolean onBack() {
        return false;
    }
}
