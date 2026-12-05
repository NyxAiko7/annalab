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

/** Floating capsule navigation: five stops, the active one on a tonal pill. */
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
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.dp(context, 6), Ui.dp(context, 6),
                Ui.dp(context, 6), Ui.dp(context, 6));
        setBackground(Ui.roundedStroke(p.surfaceBright, Ui.dp(context, 100),
                p.outline));
        setElevation(Ui.dp(context, 14));
        setClipChildren(false);
        setClipToPadding(false);

        for (int i = 0; i < names.length; i++) {
            final int index = i;

            LinearLayout item = new LinearLayout(context);
            item.setOrientation(VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            item.setContentDescription(names[i]);
            item.setMinimumHeight(Ui.dp(context, 52));
            item.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(context, 100),
                    Palette.withAlpha(p.onSurface, 0.08f)));

            ImageView icon = Ui.icon(context, iconRes[i], 22, p.muted);
            item.addView(icon, new LinearLayout.LayoutParams(
                    Ui.dp(context, 22), Ui.dp(context, 22)));

            TextView label = Ui.text(context, names[i], 11, p.muted, true);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(context, 3);
            llp.leftMargin = Ui.dp(context, 2);
            llp.rightMargin = Ui.dp(context, 2);
            item.addView(label, llp);

            item.setOnClickListener(v -> select(index, true));
            items.add(item);
            icons.add(icon);
            labels.add(label);
            addView(item, new LinearLayout.LayoutParams(0,
                    Ui.dp(context, 52), 1f));
        }
        select(0, false);
    }

    public void select(int index, boolean notify) {
        if (index < 0 || index >= items.size()) return;
        selected = index;
        for (int i = 0; i < items.size(); i++) {
            boolean on = i == selected;
            LinearLayout item = items.get(i);
            ImageView icon = icons.get(i);
            TextView label = labels.get(i);
            int fg = on ? palette.onPrimaryContainer : palette.muted;
            item.setBackground(on
                    ? Ui.ripple(palette.primaryContainer, Ui.dp(getContext(), 100),
                    Palette.withAlpha(palette.onPrimaryContainer, 0.10f))
                    : Ui.ripple(Color.TRANSPARENT, Ui.dp(getContext(), 100),
                    Palette.withAlpha(palette.onSurface, 0.08f)));
            icon.setColorFilter(fg);
            label.setTextColor(fg);
            if (on) {
                item.setAlpha(0.94f);
                item.animate().alpha(1f).setDuration(180).start();
            } else {
                item.setAlpha(1f);
            }
        }
        if (notify && listener != null) listener.onSelected(index);
    }

    public int selected() {
        return selected;
    }
}
