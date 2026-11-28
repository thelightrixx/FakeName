package de.lightrixx.fakename;

import org.bukkit.plugin.java.JavaPlugin;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

final class FakeNameAuftraege implements AutoCloseable {
    private final JavaPlugin plugin;
    private final ThreadPoolExecutor worker;
    private volatile boolean geschlossen;
    FakeNameAuftraege(JavaPlugin plugin) {
        this.plugin = plugin;
        worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(128), runnable -> {
            var thread = new Thread(runnable, "FakeName-Speicher"); thread.setDaemon(true); return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
    }
    <T> void ausfuehren(Callable<T> work, Consumer<T> success, Consumer<Throwable> failure) {
        try {
            worker.execute(() -> {
                try { T value = work.call(); zurueck(() -> success.accept(value)); }
                catch (Exception error) {
                    if (error instanceof IllegalArgumentException) plugin.getSLF4JLogger().debug("FakeName-Änderung abgewiesen: {}", error.getMessage());
                    else plugin.getSLF4JLogger().warn("FakeName-Änderung konnte nicht gespeichert werden.", error);
                    zurueck(() -> failure.accept(error));
                }
            });
        } catch (RejectedExecutionException error) { failure.accept(error); }
    }
    private void zurueck(Runnable work) {
        if (geschlossen) return;
        try { plugin.getServer().getScheduler().runTask(plugin, () -> { if (!geschlossen && plugin.isEnabled()) work.run(); }); }
        catch (IllegalStateException failure) { if (!geschlossen) plugin.getSLF4JLogger().warn("Rückmeldung konnte nicht eingeplant werden.", failure); }
    }
    int wartend() { return worker.getQueue().size(); }
    @Override public void close() {
        geschlossen = true; worker.shutdown();
        try {
            if (!worker.awaitTermination(10, TimeUnit.SECONDS)) {
                var verworfen = worker.shutdownNow();
                plugin.getSLF4JLogger().warn("FakeName beendet: {} noch nicht gestartete Änderungen verworfen.", verworfen.size());
            }
        } catch (InterruptedException failure) { Thread.currentThread().interrupt(); var verworfen = worker.shutdownNow(); plugin.getSLF4JLogger().warn("Warten auf FakeName-Speicherung unterbrochen; {} wartende Änderungen verworfen.", verworfen.size(), failure); }
    }
}
