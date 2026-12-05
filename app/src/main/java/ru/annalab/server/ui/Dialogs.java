package ru.annalab.server.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.annalab.server.util.Format;

public final class Dialogs {
    private Dialogs() {
    }

    public interface Action {
        void run();
    }

    /** Runs on confirm and keeps the dialog open when it returns false. */
    public interface FormAction {
        boolean run();
    }

    public static void confirm(Activity activity, Palette p, String title, String message,
                               String cancel, String confirm, boolean danger, Action onConfirm) {
        TextView body = Ui.text(activity, message, 13.5f, p.muted, false);
        body.setLineSpacing(Ui.dp(activity, 3), 1f);
        show(activity, p, title, body, cancel, confirm, danger, onConfirm);
    }

    public static void content(Activity activity, Palette p, String title, String subtitle,
                               String bodyText, String copyLabel) {
        LinearLayout body = Ui.column(activity);
        if (!TextUtils.isEmpty(subtitle)) {
            TextView sub = Ui.mono(activity, subtitle, 10, p.muted, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.bottomMargin = Ui.dp(activity, 10);
            body.addView(sub, slp);
        }
        TextView text = Ui.mono(activity, bodyText, 11.5f, p.onSurface, false);
        text.setTextIsSelectable(true);
        text.setLineSpacing(Ui.dp(activity, 3), 1f);
        text.setBackground(Ui.rounded(p.surfaceContainer, Ui.dp(activity, 16)));
        text.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 12),
                Ui.dp(activity, 14), Ui.dp(activity, 12));

        final int maxHeight = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.46f);
        ScrollView scroll = new ScrollView(activity) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            }
        };
        scroll.setClipToPadding(false);
        scroll.addView(text);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        body.addView(scroll, slp);

        show(activity, p, title, body, "Закрыть", copyLabel, false,
                () -> Ui.copy(activity, title, bodyText));
    }

    public static Dialog show(Activity activity, Palette p, String title, View body,
                              String cancel, String confirm, boolean danger, Action onConfirm) {
        return build(activity, p, title, body, cancel, confirm, danger,
                onConfirm == null ? null : () -> {
                    onConfirm.run();
                    return true;
                });
    }

    /** Same dialog, but the confirm button can validate and keep the dialog open. */
    public static Dialog form(Activity activity, Palette p, String title, View body,
                              String cancel, String confirm, boolean danger, FormAction onConfirm) {
        return build(activity, p, title, body, cancel, confirm, danger, onConfirm);
    }

    private static Dialog build(Activity activity, Palette p, String title, View body,
                                String cancel, String confirm, boolean danger,
                                FormAction onConfirm) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);

        FrameLayout root = new FrameLayout(activity);
        root.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16),
                Ui.dp(activity, 16), Ui.dp(activity, 16));

        LinearLayout card = Ui.column(activity);
        card.setBackground(Ui.roundedStroke(p.surfaceBright, Ui.dp(activity, 24),
                p.outlineVariant));
        card.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 20),
                Ui.dp(activity, 20), Ui.dp(activity, 18));
        card.setElevation(Ui.dp(activity, 12));

        TextView titleView = Ui.display(activity, title, 20, p.onSurface);
        card.addView(titleView);

        if (body != null) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Ui.dp(activity, 14);
            card.addView(body, blp);
        }

        LinearLayout actions = Ui.row(activity);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(activity, 22);
        card.addView(actions, alp);

        if (!TextUtils.isEmpty(cancel)) {
            Ui.UiButton c = Ui.button(activity, p, cancel, Ui.TEXT);
            c.setOnClickListener(v -> dialog.dismiss());
            actions.addView(c);
        }
        if (!TextUtils.isEmpty(confirm)) {
            Ui.UiButton ok = Ui.button(activity, p, confirm, danger ? Ui.DANGER : Ui.FILLED);
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.leftMargin = Ui.dp(activity, 8);
            ok.setOnClickListener(v -> {
                if (onConfirm == null || onConfirm.run()) dialog.dismiss();
            });
            actions.addView(ok, olp);
        }

        int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels
                - Ui.dp(activity, 32), Ui.dp(activity, 480));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(width,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        root.addView(card, cardLp);
        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.58f);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.CENTER);
        }

        dialog.setOnShowListener(d -> {
            if (android.os.Build.VERSION.SDK_INT >= 26
                    && !ValueAnimator.areAnimatorsEnabled()) return;
            card.setAlpha(0f);
            card.setScaleX(0.97f);
            card.setScaleY(0.97f);
            card.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(260)
                    .setInterpolator(new DecelerateInterpolator(1.3f))
                    .start();
        });
        dialog.show();
        return dialog;
    }

    public static void error(Activity activity, Palette p, String title,
                             ApiError error) {
        if (error == null) return;
        LinearLayout body = Ui.column(activity);
        TextView message = Ui.text(activity, error.message, 14, p.muted, false);
        body.addView(message);
        TextView code = Ui.codeChip(activity, p, error.code);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(activity, 8);
        body.addView(code, lp);
        show(activity, p, title, body, "Закрыть", null, false, null);
    }

    public static final class Progress {
        private final Dialog dialog;
        private final TextView message;
        private final TextView percent;
        private final ProgressBar bar;
        private final Handler main = new Handler(Looper.getMainLooper());
        private boolean dismissed;

        private Progress(Dialog dialog, TextView message, TextView percent, ProgressBar bar) {
            this.dialog = dialog;
            this.message = message;
            this.percent = percent;
            this.bar = bar;
        }

        public void setMessage(String value) {
            main.post(() -> {
                if (!dismissed && message != null) message.setText(value);
            });
        }

        public void setProgress(long done, long total) {
            main.post(() -> {
                if (dismissed) return;
                if (total > 0) {
                    int value = (int) Math.max(0, Math.min(100,
                            done * 100 / total));
                    bar.setIndeterminate(false);
                    bar.setProgress(value);
                    percent.setText(value + " % · " + Format.bytes(done)
                            + " из " + Format.bytes(total));
                } else {
                    bar.setIndeterminate(true);
                    percent.setText(Format.bytes(done));
                }
            });
        }

        public void dismiss() {
            main.post(() -> {
                if (dismissed) return;
                dismissed = true;
                dialog.dismiss();
            });
        }
    }

    public static Progress progress(Activity activity, Palette p, String title, String message) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        FrameLayout root = new FrameLayout(activity);
        root.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16),
                Ui.dp(activity, 16), Ui.dp(activity, 16));

        LinearLayout card = Ui.column(activity);
        card.setBackground(Ui.roundedStroke(p.surfaceBright, Ui.dp(activity, 24),
                p.outlineVariant));
        card.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 18),
                Ui.dp(activity, 20), Ui.dp(activity, 18));
        card.setElevation(Ui.dp(activity, 12));

        TextView titleView = Ui.display(activity, title, 20, p.onSurface);
        card.addView(titleView);

        TextView messageView = Ui.mono(activity, message, 11, p.muted, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(activity, 8);
        card.addView(messageView, mlp);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setProgressTintList(ColorStateList.valueOf(p.primary));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(p.surfaceContainerHigh));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 6));
        blp.topMargin = Ui.dp(activity, 18);
        card.addView(bar, blp);

        TextView percentView = Ui.mono(activity, "", 10.5f, p.muted, false);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(activity, 8);
        card.addView(percentView, plp);

        int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels
                - Ui.dp(activity, 48), Ui.dp(activity, 420));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(width,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        root.addView(card, cardLp);
        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.58f);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.CENTER);
        }
        dialog.show();
        return new Progress(dialog, messageView, percentView, bar);
    }

    public static final class ApiError {
        public final String message;
        public final String code;

        public ApiError(String message, String code) {
            this.message = message;
            this.code = code;
        }

        public static ApiError from(Throwable t) {
            if (t instanceof ru.annalab.server.data.ApiClient.ApiException) {
                ru.annalab.server.data.ApiClient.ApiException e =
                        (ru.annalab.server.data.ApiClient.ApiException) t;
                return new ApiError(e.getMessage(), e.code);
            }
            return new ApiError("Что-то пошло не так.", "APP-01");
        }
    }
}
