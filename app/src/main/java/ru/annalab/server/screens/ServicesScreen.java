package ru.annalab.server.screens;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import ru.annalab.server.R;
import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.Dialogs;
import ru.annalab.server.ui.Ui;
import ru.annalab.server.util.Format;

public final class ServicesScreen extends BaseScreen {
    private List<Models.Service> services;
    private ApiClient.ApiException error;
    private boolean loading;
    private boolean requested;
    private int filter;
    private String busyId;

    public ServicesScreen(Host host) {
        super(host);
    }

    @Override
    public void refresh() {
        if (requested && loading) return;
        requested = true;
        loading = true;
        if (services == null) render();
        host.repo().services(new Repository.Callback<List<Models.Service>>() {
            @Override
            public void ok(List<Models.Service> value) {
                services = value;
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

    private void render() {
        clear();
        add(header(), 0);
        add(Ui.segmented(context, palette,
                new String[]{"Все", "Работают", "Стоп"}, filter, index -> {
                    filter = index;
                    render();
                }), 14);
        if (error != null) {
            add(Ui.notice(context, palette, error.getMessage(), error.code, false,
                    services == null ? "Повторить" : null,
                    services == null ? this::refresh : null), 16);
        }
        if (services == null) {
            if (loading) add(Ui.loading(context, palette, "Смотрим службы…"), 16);
            else if (error == null) add(Ui.empty(context, palette, R.drawable.services, "Служб нет",
                    "Агент не нашёл ни одного контейнера."), 16);
            else add(footer(), 16);
            return;
        }
        List<Models.Service> visible = filtered();
        if (visible.isEmpty()) {
            String title = filter == 0 ? "Служб нет" : "Здесь пусто";
            String message = filter == 1 ? "Сейчас всё остановлено." :
                    filter == 2 ? "Все службы работают." : "Агент не нашёл контейнеров.";
            add(Ui.empty(context, palette, R.drawable.services, title, message), 16);
            return;
        }
        for (Models.Service service : visible) {
            add(serviceCard(service), 10);
        }
        add(footer(), 16);
    }

    private View header() {
        LinearLayout row = Ui.row(context);
        LinearLayout col = Ui.column(context);
        int running = 0;
        if (services != null) {
            for (Models.Service service : services) if (service.isRunning()) running++;
        }
        LinearLayout summary = Ui.row(context);
        View dot = Ui.dot(context, palette.statusDot(
                services == null || services.isEmpty() ? "neutral"
                        : running == services.size() ? "ok" : "neutral"), 8);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(context, 8), Ui.dp(context, 8));
        dlp.rightMargin = Ui.dp(context, 8);
        summary.addView(dot, dlp);
        String text;
        if (services == null) {
            text = "Смотрим, что запущено";
        } else {
            text = running + " из " + services.size() + " "
                    + (running == 1 ? "работает" : "работают");
        }
        summary.addView(Ui.text(context, text, 14, palette.muted, false));
        col.addView(summary);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);
        FrameLayout refresh = Ui.iconButton(context, palette, R.drawable.refresh,
                "Обновить", Ui.GHOST);
        refresh.setOnClickListener(v -> refresh());
        row.addView(refresh);
        return row;
    }

    private List<Models.Service> filtered() {
        List<Models.Service> out = new ArrayList<>();
        if (services == null) return out;
        for (Models.Service service : services) {
            if (filter == 1 && !service.isRunning()) continue;
            if (filter == 2 && service.isRunning()) continue;
            out.add(service);
        }
        return out;
    }

    private View serviceCard(Models.Service service) {
        boolean running = service.isRunning();
        LinearLayout card = Ui.card(context, palette);
        card.setPadding(Ui.dp(context, 14), Ui.dp(context, 14),
                Ui.dp(context, 14), Ui.dp(context, 14));

        LinearLayout head = Ui.row(context);
        FrameLayout iconBox = Ui.iconBadge(context, palette, R.drawable.services,
                running ? palette.primaryContainer : palette.surfaceContainer,
                running ? palette.onPrimaryContainer : palette.muted, 40, 20);
        head.addView(iconBox, new LinearLayout.LayoutParams(
                Ui.dp(context, 40), Ui.dp(context, 40)));

        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(context, 12);
        head.addView(col, clp);
        TextView name = Ui.text(context, service.name, 15, palette.onSurface, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(name);
        TextView image = Ui.text(context, service.image, 11, palette.muted, false);
        image.setTypeface(Ui.MONO);
        image.setSingleLine(true);
        image.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(context, 3);
        col.addView(image, ilp);
        if (!TextUtils.isEmpty(service.ports)) {
            TextView ports = Ui.text(context, "порт " + service.ports, 11, palette.muted, false);
            ports.setTypeface(Ui.MONO);
            ports.setSingleLine(true);
            ports.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = Ui.dp(context, 2);
            col.addView(ports, plp);
        }

        String chip;
        String tone;
        if ("restarting".equals(service.status)) {
            chip = "Перезапуск…";
            tone = "neutral";
        } else if (running) {
            chip = "Работает";
            tone = "ok";
        } else {
            chip = "Остановлена";
            tone = "neutral";
        }
        head.addView(Ui.statusChip(context, palette, chip, tone));
        card.addView(head);

        LinearLayout metrics = Ui.row(context);
        metrics.setBackground(Ui.rounded(palette.surfaceContainer, Ui.dp(context, 14)));
        metrics.setPadding(Ui.dp(context, 12), Ui.dp(context, 9),
                Ui.dp(context, 12), Ui.dp(context, 9));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(context, 12);
        card.addView(metrics, mlp);
        metrics.addView(metric("ЦП",
                running ? Format.oneDecimal(service.cpu) + "\u00A0%" : "—", weight()));
        metrics.addView(metric("Память", running ? Format.bytes(service.memory) : "—", weight()));
        metrics.addView(metric("Аптайм", running && !TextUtils.isEmpty(service.uptime)
                ? service.uptime : "—", weight()));

        boolean busy = service.id.equals(busyId);
        LinearLayout actions = Ui.row(context);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(context, 12);
        card.addView(actions, alp);

        if (busy) {
            ProgressBar bar = Ui.progress(context, palette);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    Ui.dp(context, 18), Ui.dp(context, 18));
            blp.rightMargin = Ui.dp(context, 8);
            actions.addView(bar, blp);
        }

        Ui.UiButton restart = Ui.button(context, palette, "Перезапустить", Ui.TONAL);
        restart.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(context, 40), 1f));
        restart.setEnabled(running && !busy);
        restart.setOnClickListener(v -> act(service, "restart", "Перезапускаем…"));
        actions.addView(restart);

        Ui.UiButton toggle = Ui.button(context, palette,
                running ? "Остановить" : "Запустить", running ? Ui.DANGER : Ui.FILLED);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, Ui.dp(context, 40), 1f);
        tlp.leftMargin = Ui.dp(context, 8);
        toggle.setLayoutParams(tlp);
        toggle.setEnabled(!busy);
        toggle.setOnClickListener(v -> {
            if (!running) {
                act(service, "start", "Запускаем…");
                return;
            }
            Dialogs.confirm(host.activity(), palette, "Остановить службу?",
                    "«" + service.name + "» перестанет отвечать, пока ты не запустишь её снова.",
                    "Отмена", "Остановить", true,
                    () -> act(service, "stop", "Останавливаем…"));
        });
        actions.addView(toggle);
        return card;
    }

    private void act(Models.Service service, String action, String toast) {
        if (busyId != null) return;
        busyId = service.id;
        render();
        host.toast(toast);
        host.repo().serviceAction(service.id, action,
                new Repository.Callback<Models.Service>() {
                    @Override
                    public void ok(Models.Service value) {
                        busyId = null;
                        String done = "start".equals(action) ? "Служба запущена" :
                                "stop".equals(action) ? "Служба остановлена" : "Служба перезапущена";
                        host.toast(done);
                        refresh();
                    }

                    @Override
                    public void error(ApiClient.ApiException e) {
                        busyId = null;
                        error = e;
                        render();
                        host.toast(e.getMessage());
                    }
                });
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View metric(String label, String metric, LinearLayout.LayoutParams lp) {
        LinearLayout col = Ui.column(context);
        TextView l = Ui.text(context, label, 10, palette.muted, false);
        col.addView(l);
        TextView value = Ui.text(context, metric, 13, palette.onSurface, true);
        Ui.tabular(value);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(context, 2);
        col.addView(value, vlp);
        col.setLayoutParams(lp);
        return col;
    }

    private View footer() {
        TextView footer = Ui.text(context, "Действия идут через агент на сервере", 12,
                palette.muted, false);
        footer.setGravity(Gravity.CENTER);
        return footer;
    }
}
