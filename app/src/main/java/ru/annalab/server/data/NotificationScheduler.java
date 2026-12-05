package ru.annalab.server.data;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;

/** Schedules the 15-minute background alert check. */
public final class NotificationScheduler {
    private static final int JOB_ID = 7303;
    private static final int ONCE_JOB_ID = 7304;
    private static final long PERIOD = 15L * 60L * 1000L;

    private NotificationScheduler() {
    }

    public static void sync(Context context) {
        Prefs prefs = new Prefs(context);
        JobScheduler scheduler = (JobScheduler)
                context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        boolean hasServer = false;
        for (Server server : prefs.servers()) {
            if (!server.demo && server.url != null && !server.url.isEmpty()) {
                hasServer = true;
                break;
            }
        }
        if (!prefs.notificationsEnabled() || !hasServer) {
            scheduler.cancel(JOB_ID);
            scheduler.cancel(ONCE_JOB_ID);
            return;
        }
        ComponentName component = new ComponentName(context, AlertJobService.class);
        JobInfo job = new JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setPeriodic(PERIOD)
                .build();
        scheduler.schedule(job);
    }

    /** Runs one check soon, so a freshly enabled switch shows results quickly. */
    public static void checkSoon(Context context) {
        Prefs prefs = new Prefs(context);
        if (!prefs.notificationsEnabled()) return;
        JobScheduler scheduler = (JobScheduler)
                context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        JobInfo job = new JobInfo.Builder(ONCE_JOB_ID,
                new ComponentName(context, AlertJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setOverrideDeadline(10_000)
                .build();
        scheduler.schedule(job);
    }
}
