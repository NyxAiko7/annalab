package ru.annalab.server.screens;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

import ru.annalab.server.R;
import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.AvatarView;
import ru.annalab.server.ui.Dialogs;
import ru.annalab.server.ui.RingView;
import ru.annalab.server.ui.StatBar;
import ru.annalab.server.ui.Ui;
import ru.annalab.server.util.Format;

public final class DashboardScreen extends BaseScreen {
    private Models.ServerStatus status;
    private ApiClient.ApiException error;
    private boolean loading;
    private boolean requested;
    private String powerBusy;
    private String powerState;
    private String powerNotice;
    private ApiClient.ApiException powerError;

    public DashboardScreen(Host host) {
        super(host);
        status = host.repo().lastStatus();
    }

    @Override
    public void refresh() {
        if (requested && loading) return;
        requested = true;
        boolean first = status == null;
        loading = true;
        if (first) render();
        host.repo().status(new Repository.Callback<Models.ServerStatus>() {
            @Override
            public void ok(Models.ServerStatus value) {
                status = value;
                error = null;
                powerError = null;
                powerNotice = null;
                powerState = null;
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
        add(greeting(), 0);
        if (error != null) {
            add(Ui.notice(context, palette, error.getMessage(), error.code, false,
                    status == null ? "Повторить" : null,
                    status == null ? this::refresh : null), 16);
        }
        if (status == null) {
            if (loading) add(Ui.loading(context, palette, "Связываемся с сервером…"), 16);
            add(footer(), 16);
            return;
        }
        add(hero(), 16);
        add(section("Перейти"), 20);
        add(shortcuts(), 8);
        add(section("Питание"), 20);
        add(powerCard(), 8);
        add(section("События"), 20);
        add(events(), 8);
        add(footer(), 18);
    }

    private View section(String label) {
        return Ui.sectionLabel(context, palette, label);
    }

    private View greeting() {
        LinearLayout row = Ui.row(context);
        LinearLayout col = Ui.column(context);
        TextView title = Ui.text(context, Format.greeting(), 26, palette.onSurface, true);
        col.addView(title);
        TextView date = Ui.text(context, Format.today(), 13, palette.muted, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(context, 4);
        col.addView(date, dlp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);
        FrameLayout refresh = Ui.iconButton(context, palette, R.drawable.refresh,
                "Обновить", Ui.GHOST);
        refresh.setOnClickListener(v -> refresh());
        row.addView(refresh);
        return row;
    }

    private View hero() {
        LinearLayout card = Ui.card(context, palette);

        LinearLayout head = Ui.row(context);
        AvatarView avatar = new AvatarView(context, palette.primary, palette.surfaceContainer);
        avatar.setContentDescription("Аватар сервера");
        head.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dp(context, 48), Ui.dp(context, 48)));

        LinearLayout nameCol = Ui.column(context);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(context, 12);
        head.addView(nameCol, nlp);
        TextView name = Ui.text(context, status.name, 16, palette.onSurface, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        nameCol.addView(name);
        TextView hostView = Ui.text(context, status.host, 11, palette.muted, false);
        hostView.setTypeface(Ui.MONO);
        hostView.setSingleLine(true);
        hostView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 3);
        nameCol.addView(hostView, hlp);

        String tone = host.repo().demo() ? "neutral" : "ok";
        String chip = host.repo().demo() ? "Демо" : "В сети";
        if (!host.repo().demo() && "shutdown".equals(powerState)) {
            chip = "Выключение";
            tone = "error";
        } else if (!host.repo().demo() && "reboot".equals(powerState)) {
            chip = "Перезагрузка";
            tone = "neutral";
        }
        head.addView(Ui.statusChip(context, palette, chip, tone));
        card.addView(head);

        card.addView(topSpaced(Ui.divider(context, palette), 14));

        LinearLayout metrics = Ui.row(context);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(context, 14);
        card.addView(metrics, mlp);

        FrameLayout ringBox = new FrameLayout(context);
        RingView ring = new RingView(context, palette.primary, palette.surfaceContainerHigh);
        ringBox.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout center = Ui.column(context);
        center.setGravity(Gravity.CENTER);
        TextView cpu = Ui.text(context, Format.percent(status.cpuUsage), 22,
                palette.onSurface, true);
        Ui.tabular(cpu);
        cpu.setGravity(Gravity.CENTER);
        center.addView(cpu);
        TextView cpuLabel = Ui.text(context, "ЦП", 10, palette.muted, false);
        cpuLabel.setGravity(Gravity.CENTER);
        center.addView(cpuLabel);
        ringBox.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        metrics.addView(ringBox, new LinearLayout.LayoutParams(
                Ui.dp(context, 100), Ui.dp(context, 100)));
        ring.setProgress((float) (status.cpuUsage / 100.0), true);

        LinearLayout facts = Ui.column(context);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = Ui.dp(context, 18);
        metrics.addView(facts, flp);
        facts.addView(fact("Аптайм", Format.uptime(status.uptimeSeconds)));
        facts.addView(fact("Нагрузка", Format.load(status.load1)));
        facts.addView(fact("Обновлено", Format.ago(status.updatedAt)));
        if (!status.os.isEmpty()) {
            TextView os = Ui.text(context, status.os, 11, palette.muted, false);
            os.setSingleLine(true);
            os.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.topMargin = Ui.dp(context, 6);
            facts.addView(os, olp);
        }

        card.addView(topSpaced(bar("Память", status.memoryUsed, status.memoryTotal), 16));
        card.addView(topSpaced(bar("Диск", status.diskUsed, status.diskTotal), 10));
        card.addView(topSpaced(network(), 14));
        return card;
    }

    private View fact(String label, String value) {
        LinearLayout row = Ui.row(context);
        TextView l = Ui.text(context, label, 12, palette.muted, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(l, llp);
        TextView v = Ui.text(context, value, 14, palette.onSurface, true);
        Ui.tabular(v);
        row.addView(v);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(context, 7);
        row.setLayoutParams(rlp);
        return row;
    }

    private View bar(String label, long used, long total) {
        LinearLayout col = Ui.column(context);
        LinearLayout labelRow = Ui.row(context);
        TextView l = Ui.text(context, label, 12, palette.muted, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelRow.addView(l, llp);
        TextView v = Ui.text(context, Format.usedOfTotal(used, total), 12, palette.muted, false);
        Ui.tabular(v);
        labelRow.addView(v);
        col.addView(labelRow);
        StatBar bar = new StatBar(context, palette.primary, palette.surfaceContainerHigh);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 6));
        blp.topMargin = Ui.dp(context, 6);
        col.addView(bar, blp);
        bar.setProgress(total > 0 ? (float) ((double) used / total) : 0f, true);
        return col;
    }

    private View network() {
        LinearLayout box = Ui.row(context);
        box.setBackground(Ui.rounded(palette.surfaceContainer, Ui.dp(context, 14)));
        box.setPadding(Ui.dp(context, 12), Ui.dp(context, 9),
                Ui.dp(context, 12), Ui.dp(context, 9));
        box.addView(Ui.icon(context, R.drawable.download, 16, palette.primary));
        box.addView(netLabel("Приём"), left(6));
        box.addView(netValue(Format.rate(status.netRx)), left(5));

        View spacer = new View(context);
        box.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        box.addView(Ui.icon(context, R.drawable.upload, 16, palette.accentIcon));
        box.addView(netLabel("Отдача"), left(6));
        box.addView(netValue(Format.rate(status.netTx)), left(5));
        return box;
    }

    private TextView netLabel(String value) {
        return Ui.text(context, value, 11, palette.muted, false);
    }

    private TextView netValue(String value) {
        TextView v = Ui.text(context, value, 13, palette.onSurface, true);
        Ui.tabular(v);
        return v;
    }

    private LinearLayout.LayoutParams left(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(context, dp);
        return lp;
    }

    private View shortcuts() {
        LinearLayout card = Ui.card(context, palette);
        card.setPadding(Ui.dp(context, 8), Ui.dp(context, 8),
                Ui.dp(context, 8), Ui.dp(context, 8));
        LinearLayout row = Ui.row(context);
        row.addView(shortcut(R.drawable.services, "Службы", 1), weight());
        row.addView(shortcut(R.drawable.files, "Файлы", 2), weight());
        row.addView(shortcut(R.drawable.terminal, "Консоль", 3), weight());
        card.addView(row);
        return card;
    }

    private LinearLayout shortcut(int icon, String label, int tab) {
        LinearLayout tile = Ui.actionTile(context, palette, icon, label, "neutral");
        tile.setOnClickListener(v -> host.navigate(tab));
        return tile;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View powerCard() {
        LinearLayout card = Ui.card(context, palette);
        card.setPadding(Ui.dp(context, 8), Ui.dp(context, 8),
                Ui.dp(context, 8), Ui.dp(context, 8));
        LinearLayout row = Ui.row(context);
        boolean enabled = powerBusy == null;
        row.addView(powerTile(R.drawable.refresh, "Перезагрузить", "accent",
                () -> confirmPower("reboot"), enabled), weight());
        row.addView(powerTile(R.drawable.power, "Выключить", "danger",
                () -> confirmPower("shutdown"), enabled), weight());
        row.addView(powerTile(R.drawable.shield, "SSH", "neutral",
                () -> confirmPower("restart-ssh"), enabled), weight());
        card.addView(row);

        if (powerBusy != null) {
            LinearLayout busy = Ui.row(context);
            busy.setGravity(Gravity.CENTER);
            busy.setPadding(0, 2, 0, 8);
            ProgressBar bar = Ui.progress(context, palette);
            busy.addView(bar, new LinearLayout.LayoutParams(
                    Ui.dp(context, 18), Ui.dp(context, 18)));
            TextView label = Ui.text(context, powerLabel(powerBusy) + "…", 12,
                    palette.muted, false);
            busy.addView(label, left(8));
            card.addView(busy);
        } else {
            TextView hint = Ui.text(context, "Каждое действие — с подтверждением.",
                    11, palette.muted, false);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(0, 2, 0, 8);
            card.addView(hint);
        }

        if (powerNotice != null) {
            card.addView(topSpaced(Ui.notice(context, palette, powerNotice, null,
                    true, null, null), 8));
        }
        if (powerError != null) {
            card.addView(topSpaced(Ui.notice(context, palette, powerError.getMessage(),
                    powerError.code, false, null, null), 8));
        }
        return card;
    }

    private LinearLayout powerTile(int icon, String label, String tone, Runnable action,
                                   boolean enabled) {
        LinearLayout tile = Ui.actionTile(context, palette, icon, label, tone);
        tile.setEnabled(enabled);
        tile.setAlpha(enabled ? 1f : 0.4f);
        if (enabled) tile.setOnClickListener(v -> action.run());
        return tile;
    }

    private void confirmPower(String action) {
        if ("reboot".equals(action)) {
            Dialogs.confirm(host.activity(), palette, "Перезагрузить сервер?",
                    "Сервер уйдёт в перезагрузку. Агент и SSH вернутся автоматически "
                            + "примерно через минуту.",
                    "Отмена", "Перезагрузить", false, () -> sendPower(action));
        } else if ("shutdown".equals(action)) {
            Dialogs.confirm(host.activity(), palette, "Выключить сервер?",
                    "Сервер выключится и останется недоступным, пока его не включат вручную.",
                    "Отмена", "Выключить", true, () -> sendPower(action));
        } else {
            Dialogs.confirm(host.activity(), palette, "Перезапустить SSH?",
                    "SSH-соединение прервётся на пару секунд. Агент и приложение продолжат работать.",
                    "Отмена", "Перезапустить", false, () -> sendPower(action));
        }
    }

    private void sendPower(String action) {
        if (powerBusy != null) return;
        powerBusy = action;
        powerError = null;
        powerNotice = null;
        render();
        host.repo().power(action, new Repository.Callback<Models.PowerResult>() {
            @Override
            public void ok(Models.PowerResult value) {
                powerBusy = null;
                if ("shutdown".equals(action)) {
                    powerState = action;
                    powerNotice = "Сервер выключается. Пульт потеряет связь, пока сервер "
                            + "не включат вручную.";
                    host.toast("Сервер выключается");
                    render();
                } else if ("reboot".equals(action)) {
                    powerState = action;
                    powerNotice = "Сервер перезагружается. Связь вернётся примерно через минуту.";
                    host.toast("Сервер перезагружается");
                    render();
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        if (powerNotice != null) refresh();
                    }, 25_000);
                } else {
                    host.toast("SSH перезапущен");
                    refresh();
                }
            }

            @Override
            public void error(ApiClient.ApiException e) {
                powerBusy = null;
                powerState = null;
                powerError = e;
                render();
                host.toast(e.getMessage());
            }
        });
    }

    private String powerLabel(String action) {
        if ("reboot".equals(action)) return "Перезагружаем";
        if ("shutdown".equals(action)) return "Выключаем";
        return "Перезапускаем SSH";
    }

    private View events() {
        LinearLayout card = Ui.card(context, palette);
        if (status.events.isEmpty()) {
            TextView empty = Ui.text(context, "Пока тихо. Здесь появятся события сервера.",
                    13, palette.muted, false);
            card.addView(empty);
            return card;
        }
        List<Models.Event> events = status.events;
        int limit = Math.min(events.size(), 4);
        for (int i = 0; i < limit; i++) {
            View row = eventRow(events.get(i));
            card.addView(topSpaced(row, i == 0 ? 0 : 10));
            if (i < limit - 1) card.addView(topSpaced(Ui.divider(context, palette), 10));
        }
        return card;
    }

    private View eventRow(Models.Event event) {
        LinearLayout row = Ui.row(context);
        row.setGravity(Gravity.TOP);
        View dot = Ui.dot(context, palette.statusDot(event.tone), 8);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(context, 8), Ui.dp(context, 8));
        dlp.topMargin = Ui.dp(context, 6);
        dlp.rightMargin = Ui.dp(context, 10);
        row.addView(dot, dlp);
        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, clp);
        TextView title = Ui.text(context, event.title, 14, palette.onSurface, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(title);
        if (!event.detail.isEmpty()) {
            TextView detail = Ui.text(context, event.detail, 12, palette.muted, false);
            detail.setSingleLine(true);
            detail.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams det = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            det.topMargin = Ui.dp(context, 2);
            col.addView(detail, det);
        }
        TextView time = Ui.text(context, Format.ago(event.time), 12, palette.muted, false);
        Ui.tabular(time);
        LinearLayout.LayoutParams tvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvlp.leftMargin = Ui.dp(context, 10);
        row.addView(time, tvlp);
        return row;
    }

    private View footer() {
        TextView footer = Ui.text(context,
                host.repo().demo() ? "Annalab · деморежим" : "Annalab · прямой канал",
                12, palette.muted, false);
        footer.setGravity(Gravity.CENTER);
        return footer;
    }

    private View topSpaced(View view, int topDp) {
        int height = ViewGroup.LayoutParams.WRAP_CONTENT;
        if (view.getLayoutParams() != null) height = view.getLayoutParams().height;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height);
        lp.topMargin = Ui.dp(context, topDp);
        view.setLayoutParams(lp);
        return view;
    }
}
