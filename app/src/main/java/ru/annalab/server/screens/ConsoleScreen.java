package ru.annalab.server.screens;

import android.graphics.Color;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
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
    private final EditText input;
    private final FrameLayout send;
    private boolean sending;

    public ConsoleScreen(Host host) {
        this.host = host;
        this.context = host.activity();
        this.palette = host.palette();
        root = new FrameLayout(context);

        LinearLayout panel = Ui.column(context);
        panel.setPadding(Ui.dp(context, 16), Ui.dp(context, 2),
                Ui.dp(context, 16), Ui.dp(context, 16));
        root.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.row(context);
        head.addView(Ui.statusChip(context, palette, host.repo().demo() ? "демо" : "агент",
                host.repo().demo() ? "neutral" : "ok"));
        View spacer = new View(context);
        head.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView clear = Ui.text(context, "Очистить", 13, palette.primary, true);
        clear.setGravity(Gravity.CENTER);
        clear.setMinHeight(Ui.dp(context, 44));
        clear.setPadding(Ui.dp(context, 8), 0, Ui.dp(context, 2), 0);
        clear.setClickable(true);
        clear.setFocusable(true);
        clear.setOnClickListener(v -> {
            AppState.clearConsole();
            render();
        });
        head.addView(clear);
        panel.addView(head);

        TextView hint = Ui.text(context, "Команды уходят на сервер и выполняются агентом",
                12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 2);
        panel.addView(hint, hlp);

        LinearLayout card = Ui.column(context);
        card.setBackground(Ui.roundedStroke(palette.terminal, Ui.dp(context, 24),
                palette.outlineVariant));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        clp.topMargin = Ui.dp(context, 14);
        panel.addView(card, clp);

        LinearLayout bar = Ui.row(context);
        bar.setPadding(Ui.dp(context, 14), 0, Ui.dp(context, 14), 0);
        bar.setMinimumHeight(Ui.dp(context, 38));
        bar.addView(Ui.dot(context, palette.terminalPrompt, 7));
        bar.addView(new View(context), new LinearLayout.LayoutParams(Ui.dp(context, 6), 1));
        bar.addView(Ui.dot(context, palette.accentIcon, 7));
        bar.addView(new View(context), new LinearLayout.LayoutParams(Ui.dp(context, 6), 1));
        bar.addView(Ui.dot(context, Palette.withAlpha(palette.terminalMuted, 0.8f), 7));
        TextView session = Ui.text(context, "stdout", 11, palette.terminalMuted, true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = Ui.dp(context, 12);
        bar.addView(session, slp);
        bar.addView(Ui.dot(context, palette.statusOkDot, 6));
        TextView liveText = Ui.text(context, "на связи", 11, palette.terminalMuted, false);
        LinearLayout.LayoutParams ltp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ltp.leftMargin = Ui.dp(context, 6);
        bar.addView(liveText, ltp);
        card.addView(bar);
        View barLine = new View(context);
        barLine.setBackgroundColor(Palette.withAlpha(palette.terminalMuted, 0.18f));
        card.addView(barLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(context, 1))));

        output = Ui.mono(context, "", 12, palette.terminalText, false);
        output.setTextIsSelectable(true);
        output.setLineSpacing(Ui.dp(context, 3), 1f);
        output.setPadding(Ui.dp(context, 14), Ui.dp(context, 12),
                Ui.dp(context, 14), Ui.dp(context, 12));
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
        qlp.topMargin = Ui.dp(context, 14);
        panel.addView(quickRow, qlp);

        LinearLayout composer = Ui.row(context);
        composer.setBackground(Ui.roundedStroke(palette.surfaceBright, Ui.dp(context, 100),
                palette.outlineVariant));
        composer.setPadding(Ui.dp(context, 16), 0, Ui.dp(context, 6), 0);
        composer.setMinimumHeight(Ui.dp(context, 52));
        LinearLayout.LayoutParams complp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        complp.topMargin = Ui.dp(context, 10);
        panel.addView(composer, complp);

        TextView prompt = Ui.mono(context, "$", 15, palette.primary, true);
        composer.addView(prompt);
        input = new EditText(context);
        input.setBackground(null);
        input.setHint("команда");
        input.setHintTextColor(Palette.withAlpha(palette.muted, 0.85f));
        input.setTextColor(palette.onSurface);
        input.setTextSize(13);
        input.setTypeface(Ui.MONO);
        input.setIncludeFontPadding(false);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setPadding(Ui.dp(context, 10), 0, Ui.dp(context, 10), 0);
        input.setGravity(Gravity.CENTER_VERTICAL);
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
                Ui.dp(context, 50), 1f));
        send = Ui.iconButton(context, palette, R.drawable.send, "Выполнить", Ui.ACCENT);
        send.setOnClickListener(v -> send(input.getText().toString()));
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                Ui.dp(context, 42), Ui.dp(context, 42));
        slp2.leftMargin = Ui.dp(context, 4);
        composer.addView(send, slp2);

        render();
    }

    private View quick() {
        LinearLayout row = Ui.row(context);
        String[] commands = {"uptime", "df -h", "free -m", "docker ps"};
        for (String command : commands) {
            TextView chip = Ui.mono(context, command, 11.5f, palette.onSurface, false);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Ui.dp(context, 40));
            chip.setPadding(Ui.dp(context, 14), 0, Ui.dp(context, 14), 0);
            chip.setBackground(Ui.rippleStroke(palette.surfaceBright, Ui.dp(context, 100),
                    palette.outlineVariant,
                    Palette.withAlpha(palette.onSurface, 0.08f)));
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> send(command));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
            sb.append("// нет команд\n// начни с uptime");
            output.setTextColor(palette.terminalMuted);
            output.setText(sb);
            return;
        }
        output.setTextColor(palette.terminalText);
        for (int i = 0; i < log.size(); i++) {
            AppState.ConsoleEntry entry = log.get(i);
            int p = sb.length();
            sb.append("$ ");
            sb.setSpan(new ForegroundColorSpan(palette.terminalPrompt), p, sb.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            int c = sb.length();
            sb.append(entry.command).append("\n");
            sb.setSpan(new ForegroundColorSpan(palette.terminalText), c, sb.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (entry.pending) {
                int pending = sb.length();
                sb.append("выполняется…");
                sb.setSpan(new ForegroundColorSpan(palette.terminalMuted), pending, sb.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (entry.output != null) {
                int o = sb.length();
                sb.append(entry.output);
                sb.setSpan(new ForegroundColorSpan(entry.exitCode == 0
                        ? palette.terminalText : palette.terminalError), o, sb.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (entry.exitCode != 0) {
                    int codeStart = sb.length();
                    if (entry.code != null) {
                        sb.append("\n[").append(entry.code).append("]");
                    } else {
                        sb.append("\n[код ").append(String.valueOf(entry.exitCode)).append("]");
                    }
                    sb.setSpan(new ForegroundColorSpan(palette.terminalError), codeStart,
                            sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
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
