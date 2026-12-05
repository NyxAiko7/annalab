package ru.annalab.server;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ru.annalab.server.data.NotificationScheduler;

/** Restores the periodic alert job after a reboot or app update. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationScheduler.sync(context);
    }
}
