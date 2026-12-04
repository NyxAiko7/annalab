package ru.annalab.server.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.annalab.server.data.ApiClient.ApiException;

public final class Repository {
    public interface Callback<T> {
        void ok(T value);

        void error(ApiException e);
    }

    private static Repository instance;
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);

    private final Prefs prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ApiClient api;
    private Models.ServerStatus lastStatus;

    private Repository(Context context) {
        prefs = new Prefs(context);
        configure();
    }

    public static synchronized Repository get(Context context) {
        if (instance == null) instance = new Repository(context);
        return instance;
    }

    public Prefs prefs() {
        return prefs;
    }

    public void configure() {
        Server server = prefs.activeServer();
        api = new ApiClient(server == null ? "" : server.url,
                server == null ? "" : server.token);
        lastStatus = null;
    }

    public List<Server> servers() {
        return prefs.servers();
    }

    public Server activeServer() {
        return prefs.activeServer();
    }

    public void selectServer(String id) {
        prefs.selectServer(id);
        configure();
    }

    public Server addServer(String name, String url, String token, boolean demo) {
        Server server = prefs.addServer(name, url, token, demo);
        configure();
        return server;
    }

    public void updateServer(Server server) {
        prefs.updateServer(server);
        configure();
    }

    public void removeServer(String id) {
        prefs.removeServer(id);
        configure();
    }

    public void updateActiveConnection(String name, String url, String token, boolean demo) {
        prefs.updateActiveConnection(name, url, token, demo);
        configure();
    }

    public boolean demo() {
        return prefs.demo();
    }

    public Models.ServerStatus lastStatus() {
        return lastStatus;
    }

    public void status(Callback<Models.ServerStatus> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().status()), 360);
            return;
        }
        IO.execute(() -> {
            try {
                Models.ServerStatus status = api.status();
                main.post(() -> {
                    lastStatus = status;
                    cb.ok(status);
                });
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void services(Callback<List<Models.Service>> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().services()), 320);
            return;
        }
        IO.execute(() -> {
            try {
                List<Models.Service> list = api.services();
                main.post(() -> cb.ok(list));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void serviceAction(String id, String action, Callback<Models.Service> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().serviceAction(id, action)), 520);
            return;
        }
        IO.execute(() -> {
            try {
                api.serviceAction(id, action);
                main.post(() -> cb.ok(null));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void power(String action, Callback<Models.PowerResult> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().power(action)), 480);
            return;
        }
        IO.execute(() -> {
            try {
                Models.PowerResult result = api.power(action);
                main.post(() -> cb.ok(result));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void files(String path, Callback<List<Models.FileEntry>> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().files(path)), 260);
            return;
        }
        IO.execute(() -> {
            try {
                List<Models.FileEntry> list = api.files(path);
                main.post(() -> cb.ok(list));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void readFile(String path, Callback<Models.FileContent> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().content(path)), 300);
            return;
        }
        IO.execute(() -> {
            try {
                Models.FileContent content = api.readFile(path);
                main.post(() -> cb.ok(content));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void command(String command, Callback<Models.CommandResult> cb) {
        if (demo()) {
            main.postDelayed(() -> cb.ok(DemoData.get().command(command)), 480);
            return;
        }
        IO.execute(() -> {
            try {
                Models.CommandResult result = api.command(command);
                main.post(() -> cb.ok(result));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void testConnection(String url, String token, Callback<Models.ServerStatus> cb) {
        ApiClient client = new ApiClient(url, token);
        IO.execute(() -> {
            try {
                Models.ServerStatus status = client.status();
                main.post(() -> cb.ok(status));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    public void saveConnection(String url, String token, boolean demo) {
        prefs.saveConnection(url, token, demo);
        configure();
    }
}
