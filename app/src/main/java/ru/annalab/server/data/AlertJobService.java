package ru.annalab.server.data;

import android.app.job.JobParameters;
import android.app.job.JobService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Periodic background check for server outages, stopped services and full disks. */
public final class AlertJobService extends JobService {
    private static final int NOTIFICATION_ID = 7301;
    private static final int DISK_THRESHOLD = 90;
    private static final int DISK_RESET = 85;
    private static final int MEMORY_THRESHOLD = 90;
    private static final int MEMORY_RESET = 85;

    @Override
    public boolean onStartJob(JobParameters params) {
        final Prefs prefs = new Prefs(this);
        if (!prefs.notificationsEnabled()) {
            jobFinished(params, false);
            return false;
        }
        new Thread(() -> {
            try {
                checkAll(prefs);
            } catch (Throwable ignored) {
                // A broken server must never crash the job.
            } finally {
                jobFinished(params, false);
            }
        }, "annalab-alerts").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    private void checkAll(Prefs prefs) {
        for (Server server : prefs.servers()) {
            if (server.demo || server.url == null || server.url.isEmpty()) continue;
            checkServer(server, prefs);
        }
    }

    private void checkServer(Server server, Prefs prefs) {
        AlertState state = AlertState.parse(prefs.alertState(server.id));
        ApiClient api = new ApiClient(server.url, server.token);
        try {
            Models.ServerStatus status = api.status();
            if (state.seen && state.everOnline && !state.online) {
                Notify.show(this, server.id + ":offline", NOTIFICATION_ID,
                        "Сервер снова в сети", server.name + " снова отвечает.");
            }
            state.online = true;
            state.everOnline = true;
            state.seen = true;

            if (status.diskTotal > 0) {
                int percent = (int) Math.round(status.diskUsed * 100.0 / status.diskTotal);
                if (percent >= DISK_THRESHOLD && !state.diskHigh) {
                    Notify.show(this, server.id + ":disk", NOTIFICATION_ID,
                            "Диск почти заполнен",
                            server.name + ": занято " + percent + " %. Пора освободить место.");
                }
                if (percent >= DISK_THRESHOLD) state.diskHigh = true;
                else if (percent < DISK_RESET) state.diskHigh = false;
            }

            if (status.memoryTotal > 0) {
                int percent = (int) Math.round(status.memoryUsed * 100.0 / status.memoryTotal);
                if (percent >= MEMORY_THRESHOLD && !state.memoryHigh) {
                    Notify.show(this, server.id + ":memory", NOTIFICATION_ID,
                            "Память почти закончилась",
                            server.name + ": занято " + percent + " %.");
                }
                if (percent >= MEMORY_THRESHOLD) state.memoryHigh = true;
                else if (percent < MEMORY_RESET) state.memoryHigh = false;
            }

            try {
                List<Models.Service> services = api.services();
                if (!services.isEmpty()) {
                    Set<String> names = new HashSet<>();
                    Set<String> stopped = new HashSet<>();
                    for (Models.Service service : services) {
                        String name = service.name == null || service.name.isEmpty()
                                ? service.id : service.name;
                        names.add(name);
                        if (!service.isRunning() && !"restarting".equals(service.status)) {
                            stopped.add(name);
                        }
                    }
                    List<String> newlyStopped = new ArrayList<>();
                    for (String name : stopped) {
                        if (!state.stopped.contains(name)) newlyStopped.add(name);
                    }
                    if (!newlyStopped.isEmpty()) {
                        Notify.show(this, server.id + ":stopped", NOTIFICATION_ID,
                                newlyStopped.size() == 1 ? "Служба остановлена"
                                        : "Службы остановлены",
                                server.name + ": " + names(newlyStopped));
                    }
                    List<String> recovered = new ArrayList<>();
                    for (String name : state.stopped) {
                        if (names.contains(name) && !stopped.contains(name)) {
                            recovered.add(name);
                        }
                    }
                    if (!recovered.isEmpty()) {
                        Notify.show(this, server.id + ":recovered", NOTIFICATION_ID,
                                recovered.size() == 1 ? "Служба снова работает"
                                        : "Службы снова работают",
                                server.name + ": " + names(recovered));
                    }
                    state.stopped = stopped;
                }
            } catch (ApiClient.ApiException ignored) {
                // Status is enough for this round.
            }
        } catch (ApiClient.ApiException e) {
            if (state.seen && state.online) {
                Notify.show(this, server.id + ":offline", NOTIFICATION_ID,
                        "Сервер недоступен",
                        server.name + ": " + e.getMessage());
            }
            state.online = false;
            state.seen = true;
        }
        prefs.setAlertState(server.id, state.toJson());
    }

    private static String names(List<String> values) {
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(3, values.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) sb.append(", ");
            sb.append(values.get(i));
        }
        if (values.size() > limit) {
            sb.append(" и ещё ").append(values.size() - limit);
        }
        return sb.toString();
    }

    private static final class AlertState {
        boolean seen;
        boolean online;
        boolean everOnline;
        boolean diskHigh;
        boolean memoryHigh;
        Set<String> stopped = new HashSet<>();

        static AlertState parse(String raw) {
            AlertState state = new AlertState();
            if (raw == null || raw.trim().isEmpty()) return state;
            try {
                JSONObject o = new JSONObject(raw);
                state.seen = o.optBoolean("seen", false);
                state.online = o.optBoolean("online", false);
                state.everOnline = o.optBoolean("everOnline", false);
                state.diskHigh = o.optBoolean("diskHigh", false);
                state.memoryHigh = o.optBoolean("memoryHigh", false);
                JSONArray stopped = o.optJSONArray("stopped");
                if (stopped != null) {
                    for (int i = 0; i < stopped.length(); i++) {
                        String name = stopped.optString(i, "");
                        if (!name.isEmpty()) state.stopped.add(name);
                    }
                }
            } catch (Exception ignored) {
            }
            return state;
        }

        String toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("seen", seen);
                o.put("online", online);
                o.put("everOnline", everOnline);
                o.put("diskHigh", diskHigh);
                o.put("memoryHigh", memoryHigh);
                JSONArray stoppedArray = new JSONArray();
                for (String name : stopped) stoppedArray.put(name);
                o.put("stopped", stoppedArray);
            } catch (Exception ignored) {
            }
            return o.toString();
        }
    }
}
