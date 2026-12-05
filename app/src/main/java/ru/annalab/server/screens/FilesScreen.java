package ru.annalab.server.screens;

import android.app.Dialog;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.OpenableColumns;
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
import ru.annalab.server.ui.ZoomableImageView;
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
        add(breadcrumb(), 2);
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
        add(hint(), 14);
    }

    private View breadcrumb() {
        LinearLayout row = Ui.row(context);

        if (!"/".equals(path)) {
            FrameLayout up = Ui.iconButton(context, palette, R.drawable.back,
                    "Наверх", Ui.GHOST);
            up.setOnClickListener(v -> navigate(parent(path)));
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                    Ui.dp(context, 44), Ui.dp(context, 44));
            ulp.rightMargin = Ui.dp(context, 6);
            row.addView(up, ulp);
        }

        LinearLayout bar = Ui.row(context);
        bar.setBackground(Ui.rippleStroke(palette.surfaceBright, Ui.dp(context, 100),
                palette.outlineVariant, Palette.withAlpha(palette.onSurface, 0.08f)));
        bar.setPadding(Ui.dp(context, 14), 0, Ui.dp(context, 10), 0);
        bar.setMinimumHeight(Ui.dp(context, 44));
        bar.setClickable(true);
        bar.setFocusable(true);
        bar.setContentDescription("Изменить путь");
        bar.setOnClickListener(v -> editPath());
        bar.addView(Ui.icon(context, R.drawable.folder, 18, palette.primary));
        TextView label = Ui.mono(context, path, 12.5f, palette.onSurface, false);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = Ui.dp(context, 9);
        bar.addView(label, llp);
        bar.addView(Ui.icon(context, R.drawable.chevron, 16, palette.muted));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                Ui.dp(context, 44), 1f);
        row.addView(bar, blp);

        FrameLayout refresh = Ui.iconButton(context, palette, R.drawable.refresh,
                "Обновить папку", Ui.GHOST);
        refresh.setOnClickListener(v -> {
            entries = null;
            requested = false;
            refresh();
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                Ui.dp(context, 44), Ui.dp(context, 44));
        rlp.leftMargin = Ui.dp(context, 8);
        row.addView(refresh, rlp);

        FrameLayout upload = Ui.iconButton(context, palette, R.drawable.upload,
                "Загрузить файл", Ui.ACCENT);
        upload.setOnClickListener(v -> chooseUpload());
        LinearLayout.LayoutParams uploadLp = new LinearLayout.LayoutParams(
                Ui.dp(context, 44), Ui.dp(context, 44));
        uploadLp.leftMargin = Ui.dp(context, 8);
        row.addView(upload, uploadLp);
        return row;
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
                12.5f, palette.muted, false);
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
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(context, 1)));
                dlp.leftMargin = Ui.dp(context, 62);
                dlp.rightMargin = Ui.dp(context, 12);
                card.addView(divider, dlp);
            }
        }
        return card;
    }

    private View fileRow(Models.FileEntry entry) {
        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(Ui.dp(context, 58));
        row.setPadding(Ui.dp(context, 8), Ui.dp(context, 7),
                Ui.dp(context, 8), Ui.dp(context, 7));
        row.setBackground(Ui.ripple(android.graphics.Color.TRANSPARENT,
                Ui.dp(context, 16), Palette.withAlpha(palette.onSurface, 0.07f)));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(entry.name);

        FrameLayout iconBox = new FrameLayout(context);
        iconBox.setBackground(Ui.rounded(entry.directory ? palette.primaryContainer
                : palette.surfaceContainer, Ui.dp(context, 14)));
        iconBox.addView(Ui.icon(context,
                        entry.directory ? R.drawable.folder : R.drawable.file, 20,
                        entry.directory ? palette.onPrimaryContainer : palette.muted),
                new FrameLayout.LayoutParams(Ui.dp(context, 20), Ui.dp(context, 20),
                        Gravity.CENTER));
        row.addView(iconBox, new LinearLayout.LayoutParams(
                Ui.dp(context, 42), Ui.dp(context, 42)));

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
        if (!entry.directory && entry.isImage()) meta = "фото  ·  " + meta;
        if (!TextUtils.isEmpty(entry.modified)) meta += "  ·  " + entry.modified;
        TextView sub = Ui.text(context, meta, 11.5f, palette.muted, false);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(context, 3);
        col.addView(sub, slp);

        if (entry.directory) {
            row.addView(Ui.icon(context, R.drawable.chevron, 18, palette.muted));
            row.setOnClickListener(v -> navigate(entry.path));
        } else {
            FrameLayout save = Ui.iconButton(context, palette, R.drawable.download,
                    "Скачать файл", Ui.GHOST);
            save.setOnClickListener(v -> download(entry));
            row.addView(save, new LinearLayout.LayoutParams(
                    Ui.dp(context, 40), Ui.dp(context, 40)));
            row.setOnClickListener(v -> {
                if (entry.isImage()) {
                    openPhoto(entry);
                } else {
                    open(entry);
                }
            });
        }
        return row;
    }

    private void open(Models.FileEntry entry) {
        if (opening) return;
        if (entry.binary) {
            host.toast("Двоичный файл. Нажми ↓, чтобы скачать.");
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

    private void openPhoto(Models.FileEntry entry) {
        if (opening) return;
        opening = true;
        host.toast("Загружаем фото…");
        host.repo().photo(entry.path, new Repository.Callback<Bitmap>() {
            @Override
            public void ok(Bitmap value) {
                opening = false;
                showPhoto(entry, value);
            }

            @Override
            public void error(ApiClient.ApiException e) {
                opening = false;
                Dialogs.error(host.activity(), palette, "Не удалось открыть фото",
                        new Dialogs.ApiError(e.getMessage(), e.code));
            }
        });
    }

    private void showPhoto(Models.FileEntry entry, Bitmap bitmap) {
        LinearLayout body = Ui.column(context);
        TextView pathView = Ui.mono(context, entry.path, 11, palette.muted, false);
        pathView.setSingleLine(true);
        pathView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        body.addView(pathView);
        ZoomableImageView image = new ZoomableImageView(context);
        image.setContentDescription(entry.name);
        image.setImageBitmap(bitmap);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (context.getResources().getDisplayMetrics().heightPixels * 0.52f));
        ilp.topMargin = Ui.dp(context, 10);
        body.addView(image, ilp);
        TextView hint = Ui.text(context, "Двумя пальцами — масштаб, двойной тап — приблизить.",
                12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 8);
        body.addView(hint, hlp);
        Dialogs.show(host.activity(), palette, entry.name, body,
                "Закрыть", "Скачать", false, () -> download(entry));
    }

    private void download(Models.FileEntry entry) {
        host.createFile(entry.name, uri -> {
            if (uri == null) return;
            final Dialogs.Progress progress = Dialogs.progress(host.activity(), palette,
                    "Скачивание", entry.name);
            host.repo().downloadFile(entry.path, context.getContentResolver(), uri,
                    progress::setProgress,
                    new Repository.Callback<Long>() {
                        @Override
                        public void ok(Long value) {
                            progress.dismiss();
                            host.toast("Сохранено · " + Format.bytes(value == null ? 0 : value));
                        }

                        @Override
                        public void error(ApiClient.ApiException e) {
                            progress.dismiss();
                            Dialogs.error(host.activity(), palette,
                                    "Не удалось скачать файл",
                                    new Dialogs.ApiError(e.getMessage(), e.code));
                        }
                    });
        });
    }

    private void chooseUpload() {
        host.pickFile(uri -> {
            if (uri == null) return;
            PickedFile picked = inspect(uri);
            startUpload(uri, picked, false);
        });
    }

    private void startUpload(final Uri uri, final PickedFile picked, final boolean overwrite) {
        final Dialogs.Progress progress = Dialogs.progress(host.activity(), palette,
                "Загрузка", picked.name);
        host.repo().uploadFile(path, picked.name, context.getContentResolver(), uri,
                picked.size, overwrite, progress::setProgress,
                new Repository.Callback<String>() {
                    @Override
                    public void ok(String value) {
                        progress.dismiss();
                        host.toast("Загружено: " + picked.name);
                        entries = null;
                        requested = false;
                        refresh();
                    }

                    @Override
                    public void error(ApiClient.ApiException e) {
                        progress.dismiss();
                        if ("HTTP-409".equals(e.code)) {
                            Dialogs.confirm(host.activity(), palette,
                                    "Файл уже существует",
                                    "«" + picked.name + "» уже есть в этой папке. Заменить его?",
                                    "Отмена", "Заменить", true,
                                    () -> startUpload(uri, picked, true));
                            return;
                        }
                        Dialogs.error(host.activity(), palette, "Не удалось загрузить файл",
                                new Dialogs.ApiError(e.getMessage(), e.code));
                    }
                });
    }

    private PickedFile inspect(Uri uri) {
        PickedFile picked = new PickedFile();
        picked.name = "file";
        picked.size = -1;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameColumn >= 0) {
                    String value = cursor.getString(nameColumn);
                    if (!TextUtils.isEmpty(value)) picked.name = value;
                }
                int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    picked.size = cursor.getLong(sizeColumn);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        picked.name = safeRemoteName(picked.name);
        return picked;
    }

    private static String safeRemoteName(String raw) {
        String value = raw == null ? "" : raw;
        int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
        if (slash >= 0) value = value.substring(slash + 1);
        value = value.replaceAll("\\p{Cntrl}", "").trim();
        return value.isEmpty() ? "file" : value;
    }

    private static final class PickedFile {
        String name;
        long size;
    }

    private View hint() {
        return Ui.text(context,
                "Текст открывается для чтения, фото — в просмотрщике. "
                        + "Стрелка ↓ сохраняет файл, кнопка ↑ загружает новый.",
                12.5f, palette.muted, false);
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
