package ru.annalab.server.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import ru.annalab.server.R;

/** Floating capsule navigator: 48dp stops, a tonal pill for the chosen one. */
public final class BottomNav extends LinearLayout {
    public interface Listener {
        void onSelected(int index);
    }

    private final Palette palette;
    private final List<LinearLayout> items = new ArrayList<>();
    private final List<ImageView> icons = new ArrayList<>();
    private final List<TextView> labels = new ArrayList<>();
    private int selected = -1;
    private final Listener listener;

    public BottomNav(Context context, Palette p, String[] names, int[] iconRes, Listener listener) {
        super(context);
        this.palette = p;
        this.listener = listener;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setPadding(Ui.dp(context, 6), Ui.dp(context, 6), Ui.dp(context, 6), Ui.dp(context, 6));
        int fill = p.surfaceBright;
        setBackground(Ui.roundedStroke(fill, Ui.dp(context, 100), p.outlineVariant));
        setElevation(Ui.dp(context, 10));
        setClipChildren(false);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(context);
            item.setOrientation(VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            item.setContentDescription(names[i]);
            item.setPadding(0, Ui.dp(context, 4), 0, Ui.dp(context, 4));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0,
                    Ui.dp(context, 52), 1f);
            ilp.setMargins(Ui.dp(context, 2), 0, Ui.dp(context, 2), 0);

            ImageView icon = Ui.icon(context, iconRes[i], 22, p.muted);
            LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(
                    Ui.dp(context, 22), Ui.dp(context, 22));
            iclp.gravity = Gravity.CENTER_HORIZONTAL;

            TextView label = Ui.text(context, names[i], 11, p.muted, true);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setMaxLines(1);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(context, 2);
            llp.leftMargin = Ui.dp(context, 1);
            llp.rightMargin = Ui.dp(context, 1);

            item.addView(icon, iclp);
            item.addView(label, llp);
            item.setOnClickListener(v -> select(index, true));
            items.add(item);
            icons.add(icon);
            labels.add(label);
            addView(item, ilp);
        }
        select(0, false);
    }

    public void select(int index, boolean notify) {
        if (index < 0 || index >= items.size()) return;
        selected = index;
        for (int i = 0; i < items.size(); i++) {
            boolean on = i == selected;
            LinearLayout item = items.get(i);
            if (on) {
                item.setBackground(Ui.ripple(palette.primaryContainer,
                        Ui.dp(getContext(), 100),
                        Palette.withAlpha(palette.onPrimaryContainer, 0.10f)));
            } else {
                item.setBackground(Ui.ripple(Color.TRANSPARENT,
                        Ui.dp(getContext(), 100),
                        Palette.withAlpha(palette.onSurface, 0.06f)));
            }
            ImageView icon = icons.get(i);
            icon.setColorFilter(on ? palette.primary : palette.muted);
            labels.get(i).setTextColor(on ? palette.onPrimaryContainer : palette.muted);
            if (on) {
                icon.setAlpha(0.4f);
                icon.setScaleX(0.9f);
                icon.setScaleY(0.9f);
                icon.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(240)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f))
                        .start();
            }
        }
        if (notify && listener != null) listener.onSelected(index);
    }

    public int selected() {
        return selected;
    }
}
