package ru.annalab.server.screens;

import android.app.Activity;
import android.net.Uri;
import android.view.View;

import java.util.List;

import ru.annalab.server.data.AppState;
import ru.annalab.server.data.Prefs;
import ru.annalab.server.data.Repository;
import ru.annalab.server.ui.Palette;

public interface Host {
    interface FilePick {
        void onFile(Uri uri);
    }

    Palette palette();

    Repository repo();

    Prefs prefs();

    Activity activity();

    void toast(String message);

    void navigate(int index);

    void openSettings();

    void pickFile(FilePick callback);

    void createFile(String suggestedName, FilePick callback);

    void onServerChanged();

    void onThemeChanged();

    void showOnboarding();

    void onConnected();

    List<AppState.ConsoleEntry> console();

    View view();
}
