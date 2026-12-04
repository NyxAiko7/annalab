package ru.annalab.server.screens;

import android.app.Dialog;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import ru.annalab.server.R;
import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.Dialogs;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;
import ru.annalab.server.util.Format;

public final class FilesScreen extends BaseScreen {
    private String path = "/";
    private List<Models.FileEntry> entries;
    private ApiClient.ApiException error;
    private boolean loading;
    private boolean requested;
    private boolean opening;

    public FilesScreen(Host host) {
        super(host);
        path = normalize(host.prefs().filesPath());
    }

    @Override
    public void refresh() {
        if (requested && loading) return;
        requested = true;
        loading = true;
        if (entries == null) render();
        host.repo().files(path, new Repository.Callback<List<Models.FileEntry>>() {
            @Override
            public void ok(List<Models.FileEntry> value) {
                entries = value;
                error = null;
                loading = false;
                render();
            }

            @Override
            public void error(ApiClient.ApiException e) {
                error = e;
                loading = false;
                render();
            }
        });
    }

    private void navigate(String next) {
        path = normalize(next);
        host.prefs().setFilesPath(path);
        entries = null;
        error = null;
        loading = false;
        requested = false;
        refresh();
        scrollToTop();
    }

    private void render() {
        clear();
        add(breadcrumb(), 0);
        if (error != null) {
            add(Ui.notice(context, palette, error.getMessage(), error.code, false,
                    "Повторить", this::refresh), 16);
        }
        if (entries == null) {
            if (loading) add(Ui.loading(context, palette, "Читаем папку…"), 16);
            return;
        }
        if (entries.isEmpty()) {
            add(Ui.empty(context, palette, R.drawable.folder, "Здесь пусто",
                    "В этой папке нет файлов, которые видит агент."), 16);
            add(hint(), 16);
            return;
        }
        add(fileList(), 12);
        add(hint(), 12);
    }

    private View breadcrumb() {
        LinearLayout col = Ui.column(context);
        col.addView(Ui.sectionLabel(context, palette, "Папка на сервере"));

        LinearLayout row = Ui.row(context);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(context, 8);
        col.addView(row, rlp);

        if (!"/".equals(path)) {
            FrameLayout up = Ui.iconButton(context, palette, R.drawable.back,
                    "Наверх", Ui.GHOST);
            up.setOnClickListener(v -> navigate(parent(path)));
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                    Ui.dp(context, 44), Ui.dp(context, 44));
            row.addView(up, ulp);
        }
        TextView label = Ui.text(context, path, 13, palette.onSurface, true);
        label.setTypeface(Ui.MONO);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setPadding(Ui.dp(context, 12), 0, Ui.dp(context, 12), 0);
        label.setMinHeight(Ui.dp(context, 44));
        label.setBackground(Ui.rippleStroke(palette.surfaceBright, Ui.dp(context, 14),
                palette.outlineVariant, Palette.withAlpha(palette.onSurface, 0.10f)));
        label.setClickable(true);
        label.setFocusable(true);
        label.setContentDescription("Изменить путь");
        label.setOnClickListener(v -> editPath());
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                Ui.dp(context, 44), 1f);
        llp.leftMargin = Ui.dp(context, "/".equals(path) ? 0 : 4);
        row.addView(label, llp);
        FrameLayout refresh = Ui.iconButton(context, palette, R.drawable.refresh,
                "Обновить", Ui.GHOST);
        refresh.setOnClickListener(v -> {
            entries = null;
            requested = false;
            refresh();
        });
        LinearLayout.LayoutParams ref = new LinearLayout.LayoutParams(
                Ui.dp(context, 44), Ui.dp(context, 44));
        ref.leftMargin = Ui.dp(context, 4);
        row.addView(refresh, ref);
        return col;
    }

    private void editPath() {
        final Ui.PillEditText input = Ui.input(context, palette, "/media/storage", true);
        input.setText(path);
        input.setSelection(input.getText().length());
        LinearLayout body = Ui.column(context);
        body.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView hint = Ui.text(context,
                "Путь считается от корня сервера. Например: /media/storage.",
                12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 10);
        body.addView(hint, hlp);
        Dialog dialog = Dialogs.show(host.activity(), palette, "Перейти в папку", body,
                "Отмена", "Перейти", false, () -> navigate(input.getText().toString()));
        input.requestFocus();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
    }

    private View fileList() {
        LinearLayout card = Ui.cardTight(context, palette);
        for (int i = 0; i < entries.size(); i++) {
            Models.FileEntry entry = entries.get(i);
            card.addView(fileRow(entry));
            if (i < entries.size() - 1) {
                View divider = Ui.divider(context, palette);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 1));
                dlp.leftMargin = Ui.dp(context, 52);
                dlp.rightMargin = Ui.dp(context, 12);
                card.addView(divider, dlp);
            }
        }
        return card;
    }

    private View fileRow(Models.FileEntry entry) {
        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(Ui.dp(context, 56));
        row.setPadding(Ui.dp(context, 8), Ui.dp(context, 8),
                Ui.dp(context, 10), Ui.dp(context, 8));
        row.setBackground(Ui.ripple(android.graphics.Color.TRANSPARENT,
                Ui.dp(context, 16), Palette.withAlpha(palette.onSurface, 0.08f)));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(entry.name);

        FrameLayout iconBox = new FrameLayout(context);
        iconBox.setBackground(Ui.rounded(entry.directory ? palette.primaryContainer
                : palette.surfaceContainer, Ui.dp(context, 12)));
        iconBox.addView(Ui.icon(context,
                        entry.directory ? R.drawable.folder : R.drawable.file, 20,
                        entry.directory ? palette.onPrimaryContainer : palette.muted),
                new FrameLayout.LayoutParams(Ui.dp(context, 20), Ui.dp(context, 20),
                        Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(
                Ui.dp(context, 36), Ui.dp(context, 36)));

        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(context, 12);
        row.addView(col, clp);
        TextView name = Ui.text(context, entry.name, 14, palette.onSurface, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(name);
        String meta = entry.directory ? "папка" : Format.bytes(entry.size);
        if (!TextUtils.isEmpty(entry.modified)) meta += " · " + entry.modified;
        TextView sub = Ui.text(context, meta, 12, palette.muted, false);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(context, 2);
        col.addView(sub, slp);

        if (entry.directory) {
            row.addView(Ui.icon(context, R.drawable.chevron, 18, palette.muted));
        }
        row.setOnClickListener(v -> {
            if (entry.directory) {
                navigate(entry.path);
            } else {
                open(entry);
            }
        });
        return row;
    }

    private void open(Models.FileEntry entry) {
        if (opening) return;
        if (entry.binary) {
            host.toast("Двоичный файл. Открою только текст.");
            return;
        }
        opening = true;
        host.toast("Открываем файл…");
        host.repo().readFile(entry.path, new Repository.Callback<Models.FileContent>() {
            @Override
            public void ok(Models.FileContent value) {
                opening = false;
                if (value.binary) {
                    host.toast("Это двоичный файл.");
                    return;
                }
                Dialogs.content(host.activity(), palette, entry.name, entry.path,
                        value.content, "Копировать");
            }

            @Override
            public void error(ApiClient.ApiException e) {
                opening = false;
                Dialogs.error(host.activity(), palette, "Не удалось открыть файл",
                        new Dialogs.ApiError(e.getMessage(), e.code));
            }
        });
    }

    private View hint() {
        TextView hint = Ui.text(context,
                "Annalab открывает текстовые файлы. Двоичные остаются на сервере.",
                12, palette.muted, false);
        return hint;
    }

    @Override
    public boolean onBack() {
        if (!"/".equals(path)) {
            navigate(parent(path));
            return true;
        }
        return false;
    }

    private static String parent(String path) {
        if (path == null || "/".equals(path) || path.isEmpty()) return "/";
        int slash = path.lastIndexOf('/');
        if (slash <= 0) return "/";
        return path.substring(0, slash);
    }

    private static String normalize(String value) {
        if (value == null || value.trim().isEmpty()) return "/";
        String path = value.trim();
        if (!path.startsWith("/")) path = "/" + path;
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
}
