package app.opendroiddash.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Ein einzelner Arbeitsthread, der sich nach kurzer Zeit ohne Arbeit selbst beendet. */
public final class Background {

    /** Liefert ein Ergebnis im Hintergrund. */
    public interface Work<T> {
        T run();
    }

    /** Nimmt das Ergebnis im UI-Thread entgegen. */
    public interface Callback<T> {
        void onResult(T result);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(
            1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    static {
        EXECUTOR.allowCoreThreadTimeOut(true);
    }

    private Background() {
    }

    public static <T> void run(Work<T> work, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            T result = work.run();
            MAIN.post(() -> callback.onResult(result));
        });
    }
}
