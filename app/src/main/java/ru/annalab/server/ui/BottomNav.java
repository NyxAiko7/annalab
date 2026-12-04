package ru.annalab.server.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Bottom navigation with an expanding active item. */
public final class BottomNav extends LinearLayout {
    public interface Listener {
        void onSelected(int index);
    }

    private final Palette palette;
    private final List<LinearLayout> items = new ArrayList<>();
    private final List<LinearLayout> pills = new ArrayList<>();
    private final List<ImageView> icons = new ArrayList<>();
    private final List<TextView> labels = new ArrayList<>();
    private final int[] iconRes;
    private final String[] names;
    private int selected = -1;
    private final Listener listener;

    public BottomNav(Context context, Palette p, String[] names, int[] iconRes, Listener listener) {
        super(context);
        this.palette = p;
        this.listener = listener;
        this.iconRes = iconRes;
        this.names = names;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.dp(context, 12), Ui.dp(context, 8), Ui.dp(context, 12), Ui.dp(context, 8));
        setBackgroundColor(p.surfaceContainer);
        setClipChildren(false);
        setClipToPadding(false);

        for (int i = 0; i < names.length; i++) {
            final int index = i;

            LinearLayout item = new LinearLayout(context);
            item.setOrientation(HORIZONTAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            item.setContentDescription(names[i]);
            item.setMinimumHeight(Ui.dp(context, 48));

            LinearLayout pill = new LinearLayout(context);
            pill.setOrientation(HORIZONTAL);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(Ui.dp(context, 12), Ui.dp(context, 10), Ui.dp(context, 12), Ui.dp(context, 10));
            pill.setMinimumHeight(Ui.dp(context, 44));

            ImageView icon = Ui.icon(context, iconRes[i], 22, p.muted);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                    Ui.dp(context, 22), Ui.dp(context, 22));
            pill.addView(icon, iconLp);

            TextView label = Ui.text(context, names[i], 11, p.onPrimaryContainer, true);
            label.setSingleLine(true);
            label.setMaxLines(1);
            label.setVisibility(GONE);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.leftMargin = Ui.dp(context, 8);
            pill.addView(label, llp);

            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pillLp.gravity = Gravity.CENTER;
            item.addView(pill, pillLp);

            item.setOnClickListener(v -> select(index, true));
            items.add(item);
            pills.add(pill);
            icons.add(icon);
            labels.add(label);
            addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        select(0, false);
    }

    public void select(int index, boolean notify) {
        if (index < 0 || index >= items.size()) return;
        selected = index;
        for (int i = 0; i < items.size(); i++) {
            boolean on = i == selected;
            LinearLayout pill = pills.get(i);
            ImageView icon = icons.get(i);
            TextView label = labels.get(i);
            LinearLayout item = items.get(i);
            LinearLayout.LayoutParams itemLp = (LinearLayout.LayoutParams) item.getLayoutParams();

            if (on) {
                itemLp.weight = 1.35f;
                pill.setBackground(Ui.rounded(palette.primaryContainer, Ui.dp(getContext(), 16)));
                icon.setColorFilter(palette.onPrimaryContainer);
                label.setTextColor(palette.onPrimaryContainer);
                label.setVisibility(VISIBLE);
                pill.setScaleX(0.96f);
                pill.setScaleY(0.96f);
                pill.animate().scaleX(1f).scaleY(1f).setDuration(180)
                        .setInterpolator(new DecelerateInterpolator(1.4f)).start();
            } else {
                itemLp.weight = 0.82f;
                pill.setBackground(Ui.rounded(Color.TRANSPARENT, Ui.dp(getContext(), 16)));
                icon.setColorFilter(palette.muted);
                label.setVisibility(GONE);
            }
            item.setLayoutParams(itemLp);
            item.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(getContext(), 16),
                    Palette.withAlpha(palette.onSurface, 0.06f)));
        }
        requestLayout();
        if (notify && listener != null) listener.onSelected(index);
    }

    public int selected() {
        return selected;
    }
}
