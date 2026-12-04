package ru.annalab.server.screens;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import ru.annalab.server.data.ApiClient;
import ru.annalab.server.ui.Palette;
import ru.annalab.server.ui.Ui;

abstract class BaseScreen implements Screen {
    protected final Host host;
    protected final Context context;
    protected final Palette palette;
    protected final FrameLayout root;
    protected final ScrollView scroll;
    protected final LinearLayout content;

    BaseScreen(Host host) {
        this.host = host;
        this.context = host.activity();
        this.palette = host.palette();
        root = new FrameLayout(context);
        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.column(context);
        content.setPadding(Ui.dp(context, 16), Ui.dp(context, 8),
                Ui.dp(context, 16), Ui.dp(context, 92));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public View view() {
        return root;
    }

    protected void clear() {
        content.removeAllViews();
    }

    protected void add(View view) {
        add(view, 0);
    }

    protected void add(View view, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(context, topMarginDp);
        content.addView(view, lp);
    }

    protected void addError(ApiClient.ApiException error, Runnable retry) {
        View notice = Ui.notice(context, palette, error.getMessage(), error.code, false,
                retry == null ? null : "Повторить", retry);
        add(notice, 0);
    }

    protected void addInfo(String message) {
        add(Ui.notice(context, palette, message, null, true, null, null), 0);
    }

    protected Ui.UiButton filledButton(String text) {
        return Ui.button(context, palette, text, Ui.FILLED);
    }

    protected Ui.UiButton tonalButton(String text) {
        return Ui.button(context, palette, text, Ui.TONAL);
    }

    protected void scrollToTop() {
        scroll.post(() -> scroll.smoothScrollTo(0, 0));
    }

    @Override
    public boolean onBack() {
        return false;
    }
}
