package ru.annalab.server.screens;

import android.view.View;

public interface Screen {
    View view();

    void refresh();

    boolean onBack();
}
