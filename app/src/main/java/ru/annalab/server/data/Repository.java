package ru.annalab.server.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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

    public interface Progress {
        void onProgress(long done, long total);
    }

    private static final long PHOTO_LIMIT = 64L * 1024 * 1024;

    private final Context app;
    private final Prefs prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ApiClient api;
    private Models.ServerStatus lastStatus;

    private Repository(Context context) {
        app = context.getApplicationContext();
        prefs = new Prefs(app);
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

    public void downloadFile(String path, ContentResolver resolver, Uri target,
                             Progress progress, Callback<Long> cb) {
        final ApiClient client = api;
        IO.execute(() -> {
            boolean saved = false;
            try {
                long size;
                if (demo()) {
                    Models.FileContent content = DemoData.get().content(path);
                    if (content.binary) {
                        throw new ApiException("Двоичные файлы в деморежиме не скачиваются.",
                                "DEMO-01");
                    }
                    byte[] bytes = content.content.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    try (OutputStream out = openOutput(resolver, target)) {
                        out.write(bytes);
                    }
                    size = bytes.length;
                } else {
                    try (OutputStream out = openOutput(resolver, target)) {
                        size = client.downloadFile(path, out, 0,
                                (done, total) -> progress(progress, done, total));
                    }
                }
                saved = true;
                final long fSize = size;
                main.post(() -> cb.ok(fSize));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(new ApiException(
                        "Не удалось сохранить файл на телефоне.", "FILE-01")));
            } finally {
                if (!saved) {
                    try {
                        resolver.delete(target, null, null);
                    } catch (Exception ignored) {
                    }
                }
            }
        });
    }

    public void uploadFile(String directory, String name, ContentResolver resolver, Uri source,
                           long size, boolean overwrite, Progress progress,
                           Callback<String> cb) {
        if (demo()) {
            main.post(() -> cb.error(new ApiException(
                    "В деморежиме загрузка недоступна.", "DEMO-01")));
            return;
        }
        final ApiClient client = api;
        IO.execute(() -> {
            File temp = null;
            try {
                InputStream in = resolver.openInputStream(source);
                if (in == null) {
                    throw new ApiException("Не удалось открыть выбранный файл.", "FILE-03");
                }
                long length = size;
                if (length < 0) {
                    temp = File.createTempFile("annalab-upload-", ".tmp", app.getCacheDir());
                    try (InputStream copyIn = in;
                         OutputStream copyOut = new FileOutputStream(temp)) {
                        byte[] buffer = new byte[128 * 1024];
                        long done = 0;
                        int n;
                        while ((n = copyIn.read(buffer)) > 0) {
                            copyOut.write(buffer, 0, n);
                            done += n;
                            progress(progress, done, 0);
                        }
                    }
                    in = new FileInputStream(temp);
                    length = temp.length();
                }
                try (InputStream upload = in) {
                    String remote = client.uploadFile(directory, name, upload, length, overwrite,
                            (done, total) -> progress(progress, done, total));
                    main.post(() -> cb.ok(remote));
                }
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(new ApiException(
                        "Не удалось прочитать выбранный файл.", "FILE-03")));
            } finally {
                if (temp != null) {
                    //noinspection ResultOfMethodCallIgnored
                    temp.delete();
                }
            }
        });
    }

    public void photo(String path, Callback<Bitmap> cb) {
        if (demo()) {
            main.post(() -> cb.error(new ApiException(
                    "Просмотр фото доступен с агентом.", "DEMO-01")));
            return;
        }
        final ApiClient client = api;
        IO.execute(() -> {
            try {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                client.downloadFile(path, buffer, PHOTO_LIMIT, null);
                Bitmap bitmap = decode(buffer.toByteArray());
                main.post(() -> cb.ok(bitmap));
            } catch (ApiException e) {
                main.post(() -> cb.error(e));
            } catch (Exception e) {
                main.post(() -> cb.error(ApiException.data()));
            }
        });
    }

    private void progress(Progress progress, long done, long total) {
        if (progress == null) return;
        main.post(() -> progress.onProgress(done, total));
    }

    private static OutputStream openOutput(ContentResolver resolver, Uri target) throws IOException {
        OutputStream out = resolver.openOutputStream(target, "wt");
        if (out == null) out = resolver.openOutputStream(target, "w");
        if (out == null) throw new IOException("openOutputStream returned null");
        return out;
    }

    private Bitmap decode(byte[] bytes) throws ApiException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new ApiException("Не удалось прочитать изображение.", "FILE-02");
        }
        int max = Math.max(1024, Math.min(2048,
                Math.max(app.getResources().getDisplayMetrics().widthPixels,
                        app.getResources().getDisplayMetrics().heightPixels)));
        int sample = 1;
        int largest = Math.max(bounds.outWidth, bounds.outHeight);
        while (largest / sample > max) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try {
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (bitmap == null) {
                throw new ApiException("Не удалось прочитать изображение.", "FILE-02");
            }
            return bitmap;
        } catch (OutOfMemoryError e) {
            throw new ApiException("Фото слишком большое для телефона.", "FILE-02");
        }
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
