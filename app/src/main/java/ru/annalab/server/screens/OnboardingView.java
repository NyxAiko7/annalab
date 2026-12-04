package ru.annalab.server.screens;

import android.graphics.Typeface;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.annalab.server.data.ApiClient;
import ru.annalab.server.data.Models;
import ru.annalab.server.data.Prefs;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.AvatarView;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;

/** First run: connect to an agent, or step into the demo. */
public final class OnboardingView {
    private final Host host;
    private final android.content.Context context;
    private final Palette palette;
    private final FrameLayout root;
    private final Ui.PillEditText address;
    private final Ui.PillEditText token;
    private final LinearLayout messages;
    private final Ui.UiButton connect;
    private final Ui.UiButton saveAnyway;
    private final TextView tokenToggle;
    private boolean testing;
    private boolean tokenVisible;

    public OnboardingView(Host host) {
        this.host = host;
        this.context = host.activity();
        this.palette = host.palette();
        root = new FrameLayout(context);
        root.setBackgroundColor(palette.surface);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = Ui.column(context);
        content.setPadding(Ui.dp(context, 24), Ui.dp(context, 44),
                Ui.dp(context, 24), Ui.dp(context, 40));
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AvatarView avatar = new AvatarView(context, palette.primary, palette.surfaceContainer);
        avatar.setContentDescription("Аватар приложения");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                Ui.dp(context, 96), Ui.dp(context, 96));
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(avatar, alp);

        TextView overline = Ui.text(context, "ANNALAB", 11, palette.muted, true);
        overline.setLetterSpacing(0.14f);
        overline.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = Ui.dp(context, 18);
        content.addView(overline, olp);

        TextView title = Ui.text(context, "Подключимся к дому", 26,
                palette.onSurface, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(context, 5);
        content.addView(title, tlp);

        TextView subtitle = Ui.text(context,
                "Annalab покажет, что происходит на сервере, и даст управлять службами.",
                14, palette.muted, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(context, 8);
        content.addView(subtitle, slp);

        LinearLayout card = Ui.card(context, palette);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(context, 26);
        content.addView(card, clp);

        address = Ui.input(context, palette, "http://192.168.1.10:8787", true);
        address.setText(host.prefs().url());
        card.addView(field("Адрес сервера", address));

        LinearLayout tokenLabel = Ui.row(context);
        TextView tl = Ui.text(context, "Токен доступа", 12, palette.muted, false);
        LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tokenLabel.addView(tl, tllp);
        tokenToggle = Ui.text(context, "Показать", 12, palette.primary, true);
        tokenToggle.setPadding(Ui.dp(context, 8), Ui.dp(context, 4),
                Ui.dp(context, 8), Ui.dp(context, 4));
        tokenToggle.setMinHeight(Ui.dp(context, 44));
        tokenToggle.setGravity(Gravity.CENTER);
        tokenToggle.setClickable(true);
        tokenToggle.setFocusable(true);
        tokenToggle.setOnClickListener(v -> toggleToken());
        tokenLabel.addView(tokenToggle);
        LinearLayout.LayoutParams tklp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tklp.topMargin = Ui.dp(context, 14);
        card.addView(tokenLabel, tklp);

        token = Ui.input(context, palette, "Токен из настроек агента", true);
        token.setText(host.prefs().token());
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setTransformationMethod(PasswordTransformationMethod.getInstance());
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(context, 6);
        card.addView(token, ilp);

        TextView hint = Ui.text(context,
                "Токен выдаёт агент на сервере. Можно начать и без него.",
                12, palette.muted, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(context, 12);
        card.addView(hint, hlp);

        messages = Ui.column(context);
        messages.setVisibility(View.GONE);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(context, 12);
        card.addView(messages, mlp);

        connect = Ui.button(context, palette, "Подключиться", Ui.FILLED);
        connect.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 44)));
        connect.setOnClickListener(v -> connect());
        LinearLayout.LayoutParams conlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        conlp.topMargin = Ui.dp(context, 16);
        card.addView(connect, conlp);

        saveAnyway = Ui.button(context, palette, "Сохранить без проверки", Ui.TEXT);
        saveAnyway.setVisibility(View.GONE);
        saveAnyway.setOnClickListener(v -> saveAnyway());
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 44));
        swlp.topMargin = Ui.dp(context, 4);
        card.addView(saveAnyway, swlp);

        Ui.UiButton demo = Ui.button(context, palette, "Посмотреть демо", Ui.TEXT);
        demo.setOnClickListener(v -> {
            host.repo().addServer("Деморежим", "", "", true);
            host.onConnected();
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 44));
        dlp.topMargin = Ui.dp(context, 8);
        content.addView(demo, dlp);

        TextView example = Ui.text(context, "Например, http://192.168.1.10:8787",
                12, palette.muted, false);
        example.setTypeface(Ui.MONO);
        example.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = Ui.dp(context, 18);
        content.addView(example, elp);

        TextView secure = Ui.text(context, "Токен хранится только на телефоне.",
                11, palette.muted, false);
        secure.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp2.topMargin = Ui.dp(context, 6);
        content.addView(secure, slp2);
    }

    private View field(String label, View control) {
        LinearLayout f = Ui.column(context);
        TextView l = Ui.text(context, label, 12, palette.muted, false);
        f.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(context, 6);
        f.addView(control, lp);
        return f;
    }

    private void toggleToken() {
        tokenVisible = !tokenVisible;
        token.setTransformationMethod(tokenVisible
                ? HideReturnsTransformationMethod.getInstance()
                : PasswordTransformationMethod.getInstance());
        token.setSelection(token.getText().length());
        tokenToggle.setText(tokenVisible ? "Скрыть" : "Показать");
    }

    private void connect() {
        if (testing) return;
        String url = Prefs.normalizeUrl(address.getText().toString());
        if (url.isEmpty()) {
            address.setInvalid(true);
            showError("Укажи адрес сервера.", "CFG-01");
            return;
        }
        address.setInvalid(false);
        testing = true;
        connect.setEnabled(false);
        connect.setText("Проверяем связь…");
        showMessage(null);
        host.repo().testConnection(url, token.getText().toString(),
                new Repository.Callback<Models.ServerStatus>() {
                    @Override
                    public void ok(Models.ServerStatus value) {
                        testing = false;
                        connect.setEnabled(true);
                        host.repo().addServer(value.name, url,
                                token.getText().toString(), false);
                        host.onConnected();
                    }

                    @Override
                    public void error(ApiClient.ApiException e) {
                        testing = false;
                        connect.setEnabled(true);
                        connect.setText("Подключиться");
                        showError(e.getMessage(), e.code);
                        saveAnyway.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void saveAnyway() {
        String url = Prefs.normalizeUrl(address.getText().toString());
        if (url.isEmpty()) {
            address.setInvalid(true);
            showError("Без адреса сервер не найти.", "CFG-01");
            return;
        }
        host.repo().addServer("", url, token.getText().toString(), false);
        host.onConnected();
    }

    private void showError(String message, String code) {
        showMessage(Ui.notice(context, palette, message, code, false, null, null));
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

    public View view() {
        return root;
    }
}
