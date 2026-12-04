package ru.annalab.server.screens;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import ru.annalab.server.R;
import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.AppState;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;

public final class ConsoleScreen implements Screen {
    private final Host host;
    private final android.content.Context context;
    private final Palette palette;
    private final FrameLayout root;
    private final ScrollView outputScroll;
    private final TextView output;
    private final Ui.PillEditText input;
    private final FrameLayout send;
    private boolean sending;

    public ConsoleScreen(Host host) {
        this.host = host;
        this.context = host.activity();
        this.palette = host.palette();
        root = new FrameLayout(context);

        LinearLayout panel = Ui.column(context);
        panel.setPadding(Ui.dp(context, 16), Ui.dp(context, 8),
                Ui.dp(context, 16), Ui.dp(context, 92));
        root.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.row(context);
        TextView title = Ui.text(context, "Терминал", 18, palette.onSurface, true);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = Ui.text(context, "Очистить", 12, palette.primary, true);
        clear.setGravity(Gravity.CENTER);
        clear.setMinHeight(Ui.dp(context, 44));
        clear.setPadding(Ui.dp(context, 8), 0, Ui.dp(context, 8), 0);
        clear.setClickable(true);
        clear.setFocusable(true);
        clear.setOnClickListener(v -> {
            AppState.clearConsole();
            render();
        });
        head.addView(clear);
        panel.addView(head);

        TextView hint = Ui.text(context,
                "Команды выполняются на сервере через агент.", 12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 2);
        panel.addView(hint, hlp);

        LinearLayout card = Ui.column(context);
        card.setBackground(Ui.roundedStroke(palette.surfaceContainer, Ui.dp(context, 24),
                palette.outlineVariant));
        card.setPadding(Ui.dp(context, 14), Ui.dp(context, 12),
                Ui.dp(context, 14), Ui.dp(context, 12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        clp.topMargin = Ui.dp(context, 12);
        panel.addView(card, clp);

        output = Ui.text(context, "", 12, palette.onSurface, false);
        output.setTypeface(Ui.MONO);
        output.setTextIsSelectable(true);
        output.setLineSpacing(Ui.dp(context, 3), 1f);
        output.setPadding(Ui.dp(context, 2), Ui.dp(context, 2),
                Ui.dp(context, 2), Ui.dp(context, 2));
        outputScroll = new ScrollView(context);
        outputScroll.setFillViewport(true);
        outputScroll.setClipToPadding(false);
        outputScroll.setVerticalScrollBarEnabled(false);
        outputScroll.addView(output, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(outputScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View quickRow = quick();
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = Ui.dp(context, 12);
        panel.addView(quickRow, qlp);

        LinearLayout composer = Ui.row(context);
        LinearLayout.LayoutParams complp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        complp.topMargin = Ui.dp(context, 10);
        panel.addView(composer, complp);
        input = Ui.input(context, palette, "Команда", true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_DONE) {
                send(input.getText().toString());
                return true;
            }
            return false;
        });
        composer.addView(input, new LinearLayout.LayoutParams(0,
                Ui.dp(context, 52), 1f));
        send = Ui.iconButton(context, palette, R.drawable.send, "Выполнить", Ui.ACCENT);
        send.setOnClickListener(v -> send(input.getText().toString()));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                Ui.dp(context, 44), Ui.dp(context, 44));
        slp.leftMargin = Ui.dp(context, 8);
        composer.addView(send, slp);

        render();
    }

    private View quick() {
        LinearLayout row = Ui.row(context);
        String[] commands = {"uptime", "df -h", "free -m", "docker ps"};
        for (String command : commands) {
            TextView chip = Ui.text(context, command, 13, palette.onSecondaryContainer, true);
            chip.setTypeface(Ui.MONO);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Ui.dp(context, 44));
            chip.setPadding(Ui.dp(context, 14), 0, Ui.dp(context, 14), 0);
            chip.setBackground(Ui.ripple(palette.secondaryContainer,
                    Ui.dp(context, 100), Palette.withAlpha(palette.onSecondaryContainer, 0.14f)));
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> send(command));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(context, 44));
            lp.rightMargin = Ui.dp(context, 8);
            row.addView(chip, lp);
        }
        HorizontalScrollView h = new HorizontalScrollView(context);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipToPadding(false);
        h.addView(row);
        return h;
    }

    private void send(String raw) {
        final String command = raw == null ? "" : raw.trim();
        if (command.isEmpty() || sending) return;
        sending = true;
        send.setAlpha(0.38f);
        send.setEnabled(false);
        input.setText("");
        Ui.hideKeyboard(host.activity());
        AppState.addConsole(command);
        List<AppState.ConsoleEntry> log = host.console();
        AppState.ConsoleEntry entry = log.get(log.size() - 1);
        entry.pending = true;
        render();
        host.repo().command(command, new Repository.Callback<Models.CommandResult>() {
            @Override
            public void ok(Models.CommandResult value) {
                entry.output = value.output;
                entry.exitCode = value.exitCode;
                entry.pending = false;
                sending = false;
                send.setAlpha(1f);
                send.setEnabled(true);
                render();
            }

            @Override
            public void error(ApiClient.ApiException e) {
                entry.output = e.getMessage();
                entry.code = e.code;
                entry.exitCode = -1;
                entry.pending = false;
                sending = false;
                send.setAlpha(1f);
                send.setEnabled(true);
                render();
            }
        });
    }

    private void render() {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        List<AppState.ConsoleEntry> log = host.console();
        if (log.isEmpty()) {
            sb.append("Пока пусто.\nНачни с uptime.");
            output.setTextColor(palette.muted);
            output.setText(sb);
            return;
        }
        output.setTextColor(palette.onSurface);
        for (int i = 0; i < log.size(); i++) {
            AppState.ConsoleEntry entry = log.get(i);
            int start = sb.length();
            sb.append("$ ").append(entry.command).append("\n");
            sb.setSpan(new ForegroundColorSpan(palette.primary), start, sb.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (entry.pending) {
                int p = sb.length();
                sb.append("выполняется…");
                sb.setSpan(new ForegroundColorSpan(palette.muted), p, sb.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (entry.output != null) {
                int o = sb.length();
                sb.append(entry.output);
                sb.setSpan(new ForegroundColorSpan(entry.exitCode == 0
                        ? palette.onSurface : palette.error), o, sb.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (entry.exitCode != 0) {
                    int c = sb.length();
                    if (entry.code != null) {
                        sb.append("\n[").append(entry.code).append("]");
                    } else {
                        sb.append("\n[код ").append(String.valueOf(entry.exitCode)).append("]");
                    }
                    sb.setSpan(new ForegroundColorSpan(palette.error), c, sb.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            if (i < log.size() - 1) sb.append("\n\n");
        }
        output.setText(sb);
        outputScroll.post(() -> outputScroll.fullScroll(View.FOCUS_DOWN));
    }

    @Override
    public View view() {
        return root;
    }

    @Override
    public void refresh() {
        render();
    }

    @Override
    public boolean onBack() {
        return false;
    }
}
