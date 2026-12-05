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
import ru.annalab.server.ui.Palette;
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
        add(greeting(), 2);
        if (error != null) {
            add(Ui.notice(context, palette, error.getMessage(), error.code, false,
                    status == null ? "Повторить" : null,
                    status == null ? this::refresh : null), 16);
        }
        if (status == null) {
            if (loading) add(Ui.loading(context, palette, "Связываемся с сервером…"), 16);
            add(footer(), 24);
            return;
        }
        add(serverCard(), 16);
        add(resourcesCard(), 16);
        add(powerCard(), 16);
        add(events(), 16);
        add(footer(), 22);
    }

    private View greeting() {
        LinearLayout row = Ui.row(context);
        LinearLayout col = Ui.column(context);
        TextView title = Ui.display(context, Format.greeting(), 28, palette.onSurface);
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

    private View serverCard() {
        LinearLayout card = Ui.card(context, palette);

        LinearLayout head = Ui.row(context);
        AvatarView avatar = new AvatarView(context, palette.outlineVariant,
                palette.surfaceContainerHigh);
        avatar.setContentDescription("Аватар сервера");
        head.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dp(context, 46), Ui.dp(context, 46)));

        LinearLayout nameCol = Ui.column(context);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(context, 12);
        head.addView(nameCol, nlp);
        TextView name = Ui.text(context, status.name, 16, palette.onSurface, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        nameCol.addView(name);
        TextView hostView = Ui.mono(context, status.host, 12, palette.muted, false);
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

        LinearLayout main = Ui.row(context);
        LinearLayout.LayoutParams mainLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mainLp.topMargin = Ui.dp(context, 18);
        card.addView(main, mainLp);

        FrameLayout ringBox = new FrameLayout(context);
        RingView ring = new RingView(context, palette.primary,
                Palette.withAlpha(palette.primary, 0.16f));
        ringBox.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout center = Ui.column(context);
        center.setGravity(Gravity.CENTER);
        TextView cpu = Ui.display(context, Format.percent(status.cpuUsage), 28,
                palette.onSurface);
        cpu.setGravity(Gravity.CENTER);
        center.addView(cpu);
        TextView cpuLabel = Ui.text(context, "загрузка ЦП", 11, palette.muted, false);
        cpuLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cpuLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cpuLp.topMargin = Ui.dp(context, 2);
        center.addView(cpuLabel, cpuLp);
        ringBox.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        main.addView(ringBox, new LinearLayout.LayoutParams(
                Ui.dp(context, 116), Ui.dp(context, 116)));

        LinearLayout facts = Ui.column(context);
        LinearLayout.LayoutParams factsLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        factsLp.leftMargin = Ui.dp(context, 22);
        main.addView(facts, factsLp);

        LinearLayout factRow1 = Ui.row(context);
        factRow1.addView(factCell("Аптайм", Format.uptime(status.uptimeSeconds)), weight());
        factRow1.addView(factGap());
        factRow1.addView(factCell("Нагрузка", Format.load(status.load1)), weight());
        facts.addView(factRow1);

        View rule = Ui.divider(context, palette);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(context, 1)));
        ruleLp.topMargin = Ui.dp(context, 11);
        ruleLp.bottomMargin = Ui.dp(context, 11);
        facts.addView(rule, ruleLp);

        LinearLayout factRow2 = Ui.row(context);
        factRow2.addView(factCell("Службы", status.servicesRunning + " / "
                + status.servicesTotal), weight());
        factRow2.addView(factGap());
        factRow2.addView(factCell("Обновлено", Format.ago(status.updatedAt)), weight());
        facts.addView(factRow2);

        ring.setProgress((float) (status.cpuUsage / 100.0), true);

        if (!status.os.isEmpty()) {
            TextView os = Ui.mono(context, status.os, 11.5f, palette.muted, false);
            os.setSingleLine(true);
            os.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.topMargin = Ui.dp(context, 16);
            card.addView(os, olp);
        }
        return card;
    }

    private View factCell(String label, String value) {
        LinearLayout box = Ui.column(context);
        TextView l = Ui.text(context, label, 12, palette.muted, false);
        box.addView(l);
        TextView v = Ui.text(context, value, 14.5f, palette.onSurface, true);
        Ui.tabular(v);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(context, 3);
        box.addView(v, vlp);
        return box;
    }

    private View factGap() {
        View v = new View(context);
        v.setBackgroundColor(palette.outlineVariant);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(context, 1), Ui.dp(context, 34));
        lp.leftMargin = Ui.dp(context, 10);
        lp.rightMargin = Ui.dp(context, 10);
        v.setLayoutParams(lp);
        return v;
    }

    private View resourcesCard() {
        LinearLayout card = Ui.card(context, palette);
        card.addView(cardTitle("Ресурсы"));
        card.addView(topSpaced(bar("Память", status.memoryUsed, status.memoryTotal,
                palette.primary), 16));
        card.addView(topSpaced(bar("Диск", status.diskUsed, status.diskTotal,
                palette.accentIcon), 14));
        card.addView(topSpaced(network(), 16));
        return card;
    }

    private View bar(String label, long used, long total, int color) {
        LinearLayout col = Ui.column(context);
        LinearLayout labelRow = Ui.row(context);
        TextView l = Ui.text(context, label, 13, palette.muted, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelRow.addView(l, llp);
        TextView v = Ui.text(context, Format.usedOfTotal(used, total), 12, palette.muted, false);
        Ui.tabular(v);
        labelRow.addView(v);
        col.addView(labelRow);
        float ratio = total > 0 ? (float) ((double) used / total) : 0f;
        int fill = ratio >= 0.9f ? palette.error : color;
        StatBar bar = new StatBar(context, fill,
                Palette.withAlpha(palette.primary, 0.14f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 6));
        blp.topMargin = Ui.dp(context, 8);
        col.addView(bar, blp);
        bar.setProgress(ratio, true);
        return col;
    }

    private View network() {
        LinearLayout box = Ui.row(context);
        box.setBackground(Ui.rounded(palette.surfaceContainer, Ui.dp(context, 16)));
        box.setPadding(Ui.dp(context, 14), Ui.dp(context, 12),
                Ui.dp(context, 14), Ui.dp(context, 12));
        box.addView(networkTile(R.drawable.download, "Приём", Format.rate(status.netRx),
                palette.accentIcon), weight());
        View gap = new View(context);
        gap.setBackgroundColor(palette.outlineVariant);
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(
                Ui.dp(context, 1), Ui.dp(context, 30));
        gapLp.leftMargin = Ui.dp(context, 12);
        gapLp.rightMargin = Ui.dp(context, 12);
        box.addView(gap, gapLp);
        box.addView(networkTile(R.drawable.upload, "Отдача", Format.rate(status.netTx),
                palette.primary), weight());
        return box;
    }

    private View networkTile(int iconRes, String label, String value, int tint) {
        LinearLayout box = Ui.row(context);
        box.addView(Ui.icon(context, iconRes, 18, tint));
        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(context, 10);
        box.addView(col, clp);
        TextView l = Ui.text(context, label, 12, palette.muted, false);
        col.addView(l);
        TextView v = Ui.text(context, value, 14, palette.onSurface, true);
        Ui.tabular(v);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(context, 2);
        col.addView(v, vlp);
        return box;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View powerCard() {
        LinearLayout card = Ui.card(context, palette);
        card.addView(cardTitle("Питание"));
        TextView hint = Ui.text(context, "Каждое действие — с подтверждением", 12,
                palette.muted, false);
        card.addView(topSpaced(hint, 3));

        boolean enabled = powerBusy == null;
        int firstTop = 12;

        View reboot = powerRow(R.drawable.refresh, "Перезагрузка",
                "Сервер вернётся примерно через минуту", false, enabled,
                () -> confirmPower("reboot"));
        card.addView(topSpaced(reboot, firstTop));
        card.addView(powerDivider());
        View shutdown = powerRow(R.drawable.power, "Выключить",
                "Останется недоступным, пока не включат вручную", true, enabled,
                () -> confirmPower("shutdown"));
        card.addView(shutdown);
        card.addView(powerDivider());
        View ssh = powerRow(R.drawable.shield, "Перезапустить SSH",
                "Связь прервётся на пару секунд", false, enabled,
                () -> confirmPower("restart-ssh"));
        card.addView(ssh);

        if (powerBusy != null) {
            LinearLayout busy = Ui.row(context);
            busy.setGravity(Gravity.CENTER);
            busy.setPadding(0, Ui.dp(context, 10), 0, 0);
            ProgressBar bar = Ui.progress(context, palette);
            busy.addView(bar, new LinearLayout.LayoutParams(
                    Ui.dp(context, 18), Ui.dp(context, 18)));
            TextView label = Ui.text(context, powerLabel(powerBusy) + "…", 13,
                    palette.muted, false);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.leftMargin = Ui.dp(context, 9);
            busy.addView(label, llp);
            card.addView(busy);
        }
        if (powerNotice != null) {
            card.addView(topSpaced(Ui.notice(context, palette, powerNotice, null,
                    true, null, null), 14));
        }
        if (powerError != null) {
            card.addView(topSpaced(Ui.notice(context, palette, powerError.getMessage(),
                    powerError.code, false, null, null), 14));
        }
        return card;
    }

    private View powerRow(int icon, String title, String subtitle, boolean danger,
                          boolean enabled, Runnable action) {
        LinearLayout row = Ui.row(context);
        row.setBackground(Ui.ripple(android.graphics.Color.TRANSPARENT, Ui.dp(context, 16),
                Palette.withAlpha(palette.onSurface, 0.07f)));
        row.setPadding(Ui.dp(context, 4), Ui.dp(context, 9),
                Ui.dp(context, 4), Ui.dp(context, 9));
        row.setMinimumHeight(Ui.dp(context, 58));
        row.setClickable(enabled);
        row.setFocusable(true);
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.4f);
        row.setContentDescription(title);

        int bg = danger ? palette.errorContainer : palette.secondaryContainer;
        int fg = danger ? palette.onErrorContainer : palette.onSecondaryContainer;
        FrameLayout badge = Ui.iconBadge(context, palette, icon, bg, fg, 42, 21);
        row.addView(badge, new LinearLayout.LayoutParams(
                Ui.dp(context, 42), Ui.dp(context, 42)));

        LinearLayout col = Ui.column(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(context, 12);
        row.addView(col, clp);
        TextView t = Ui.text(context, title, 14, palette.onSurface, true);
        t.setSingleLine(true);
        col.addView(t);
        TextView s = Ui.text(context, subtitle, 12, palette.muted, false);
        s.setMaxLines(2);
        s.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(context, 2);
        col.addView(s, slp);

        row.addView(Ui.icon(context, R.drawable.chevron, 18, palette.muted));
        if (enabled) row.setOnClickListener(v -> action.run());
        return row;
    }

    private View powerDivider() {
        View v = Ui.divider(context, palette);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(context, 1)));
        lp.leftMargin = Ui.dp(context, 58);
        v.setLayoutParams(lp);
        return v;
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
        card.addView(cardTitle("События"));
        if (status.events.isEmpty()) {
            TextView empty = Ui.text(context,
                    "Пока тихо — здесь появятся события сервера.", 13, palette.muted, false);
            card.addView(topSpaced(empty, 12));
            return card;
        }
        List<Models.Event> events = status.events;
        int limit = Math.min(events.size(), 4);
        for (int i = 0; i < limit; i++) {
            View row = eventRow(events.get(i));
            card.addView(topSpaced(row, i == 0 ? 12 : 12));
            if (i < limit - 1) {
                View divider = Ui.divider(context, palette);
                card.addView(topSpaced(divider, 12));
            }
        }
        return card;
    }

    private View eventRow(Models.Event event) {
        LinearLayout row = Ui.row(context);
        row.setGravity(Gravity.TOP);
        View dot = Ui.dot(context, palette.statusDot(event.tone), 8);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                Ui.dp(context, 8), Ui.dp(context, 8));
        dlp.topMargin = Ui.dp(context, 5);
        dlp.rightMargin = Ui.dp(context, 11);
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
        TextView time = Ui.text(context, Format.ago(event.time), 11, palette.muted, false);
        LinearLayout.LayoutParams tvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tvlp.leftMargin = Ui.dp(context, 10);
        tvlp.topMargin = Ui.dp(context, 2);
        row.addView(time, tvlp);
        return row;
    }

    private View cardTitle(String value) {
        return Ui.title(context, palette, value);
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
