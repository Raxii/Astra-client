package kaldrun.launcher.content;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.DataCleaner;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.net.Download;
import kaldrun.launcher.net.Downloader;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Cola de descargas. Trabaja de una en una y en segundo plano. Cada descarga usa una carpeta temporal propia, que
 * permite continuarla después de una pausa; sólo cuando todo está comprobado se instala en el perfil.
 */
public final class DownloadQueue implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger("kaldrun.downloads");
    private static final int PARALLEL = 6;
    private static final int MAX_HISTORY = 50;
    private static final long SPEED_WINDOW = 1_000_000_000L;

    public enum State { WAITING, RUNNING, PAUSED, DONE, FAILED, CANCELLED }

    /** Descarga a la carpeta indicada, que puede conservar archivos de un intento anterior, y después instala. */
    public interface Work {
        void run(Path folder, Job job) throws Exception;
    }

    /** Lo que se guarda entre sesiones. */
    public record Past(String title, String date, State state, long bytes) {
    }

    private record History(int format, List<Past> items) {
    }

    /** Una entrada de la cola. Sus campos se leen desde la interfaz. */
    public final class Job {

        public final String title;
        private final Path folder;
        private final Work work;
        private volatile State state = State.WAITING;
        private volatile long done;
        private volatile long total;
        private volatile long speed;
        private volatile String error;
        private volatile boolean installing;
        private Thread thread;
        private long windowStart;
        private long windowBytes;

        private Job(String title, Path folder, Work work) {
            this.title = title;
            this.folder = folder;
            this.work = work;
        }

        public State state() {
            return state;
        }

        public long done() {
            return done;
        }

        /** Cero mientras no se conoce. */
        public long total() {
            return total;
        }

        /** Bytes por segundo del último segundo. */
        public long speed() {
            return state == State.RUNNING ? speed : 0;
        }

        /** Negativo si aún no se puede calcular. */
        public long secondsLeft() {
            long current = speed();
            return current <= 0 || total <= 0 ? -1 : (total - done) / current;
        }

        public String error() {
            return error;
        }

        /** Mientras se copian los archivos al perfil no se puede interrumpir. */
        public boolean installing() {
            return installing;
        }

        /** Descarga varios archivos a la vez y espera a que estén todos. */
        public void fetch(List<Download> files) throws IOException {
            total = files.stream().mapToLong(d -> Math.max(0, d.size())).sum();
            AtomicLongArray received = new AtomicLongArray(files.size());
            ExecutorService pool = Executors.newFixedThreadPool(PARALLEL, Thread.ofVirtual().factory());
            try {
                var completion = new ExecutorCompletionService<Void>(pool);
                for (int i = 0; i < files.size(); i++) {
                    int index = i;
                    completion.submit(() -> {
                        downloader.fetchResumable(files.get(index), bytes -> {
                            received.set(index, bytes);
                            progress(received);
                        });
                        return null;
                    });
                }
                for (int i = 0; i < files.size(); i++) {
                    completion.take().get();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Descarga interrumpida");
            } catch (ExecutionException e) {
                throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
            } finally {
                pool.shutdownNow();
                pool.close();
            }
        }

        private synchronized void progress(AtomicLongArray received) {
            long sum = 0;
            for (int i = 0; i < received.length(); i++) {
                sum += received.get(i);
            }
            done = sum;
            long now = System.nanoTime();
            if (windowStart == 0) {
                windowStart = now;
                windowBytes = sum;
            } else if (now - windowStart >= SPEED_WINDOW) {
                speed = (sum - windowBytes) * 1_000_000_000L / (now - windowStart);
                windowStart = now;
                windowBytes = sum;
            }
        }

        /** Marca el principio de la instalación. */
        public void install() throws InterruptedIOException {
            synchronized (DownloadQueue.this) {
                if (Thread.interrupted() || state != State.RUNNING) {
                    throw new InterruptedIOException("Descarga interrumpida");
                }
                installing = true;
            }
        }
    }

    private final AppPaths paths;
    private final Downloader downloader;
    private final List<Job> jobs = new ArrayList<>();
    private final List<Past> history;
    private volatile Consumer<Job> finished = job -> { };
    private Job running;
    private int counter;
    private boolean closed;

    public DownloadQueue(AppPaths paths, Downloader downloader) throws IOException {
        this.paths = paths;
        this.downloader = downloader;
        this.history = new ArrayList<>(JsonFiles.read(historyFile(), History.class).map(History::items).orElse(List.of()));
    }

    /** Se llama fuera del hilo de la interfaz al terminar, fallar o cancelarse cada descarga. */
    public void onFinished(Consumer<Job> listener) {
        finished = listener;
    }

    public synchronized Job add(String title, Work work) {
        Job job = new Job(title, root().resolve(System.currentTimeMillis() + "-" + counter++), work);
        jobs.add(job);
        startNext();
        return job;
    }

    public synchronized List<Job> jobs() {
        return List.copyOf(jobs);
    }

    public synchronized List<Past> history() {
        return List.copyOf(history);
    }

    public synchronized void clearHistory() throws IOException {
        history.clear();
        jobs.removeIf(j -> j.state == State.DONE || j.state == State.CANCELLED);
        saveHistory();
    }

    public synchronized void pause(Job job) {
        if (job.state == State.WAITING || job.state == State.RUNNING && !job.installing) {
            stop(job, State.PAUSED);
        }
    }

    /** Continúa una descarga en pausa o reintenta una fallida, aprovechando lo ya recibido. */
    public synchronized void resume(Job job) {
        if (job.state == State.PAUSED || job.state == State.FAILED) {
            job.state = State.WAITING;
            job.error = null;
            startNext();
        }
    }

    public synchronized void cancel(Job job) {
        if (job.state == State.DONE || job.state == State.CANCELLED || job.installing) {
            return;
        }
        boolean active = job == running;
        stop(job, State.CANCELLED);
        if (!active) {
            discard(job);
            remember(job);
        }
    }

    private void stop(Job job, State next) {
        job.state = next;
        if (job == running) {
            job.thread.interrupt();
        }
    }

    private synchronized void startNext() {
        if (running != null || closed) {
            return;
        }
        for (Job job : jobs) {
            if (job.state == State.WAITING) {
                running = job;
                job.state = State.RUNNING;
                job.speed = 0;
                job.windowStart = 0;
                job.thread = Thread.ofVirtual().name("descarga").start(() -> run(job));
                return;
            }
        }
    }

    private void run(Job job) {
        Exception failure = null;
        try {
            job.work.run(job.folder, job);
        } catch (Exception e) {
            failure = e;
        }
        synchronized (this) {
            job.installing = false;
            if (job.state == State.RUNNING) { // ni pausada ni cancelada entretanto
                if (failure != null) {
                    LOG.log(Level.WARNING, "No se pudo instalar " + job.title, failure);
                    job.error = failure.getMessage() == null ? failure.toString() : failure.getMessage();
                }
                job.state = failure == null ? State.DONE : State.FAILED;
            }
            if (job.state != State.PAUSED) {
                if (job.state != State.FAILED) {
                    discard(job);
                }
                remember(job);
            }
            running = null;
            startNext();
        }
        finished.accept(job);
    }

    private void discard(Job job) {
        try {
            DataCleaner.deleteInside(paths, job.folder);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "No se pudo borrar " + job.folder, e);
        }
    }

    private void remember(Job job) {
        history.addFirst(new Past(job.title, Instant.now().toString(), job.state, job.done));
        while (history.size() > MAX_HISTORY) {
            history.removeLast();
        }
        try {
            saveHistory();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "No se pudo guardar el historial de descargas", e);
        }
    }

    private void saveHistory() throws IOException {
        JsonFiles.write(historyFile(), new History(1, List.copyOf(history)));
    }

    private Path historyFile() {
        return paths.config().resolve("downloads.json");
    }

    private Path root() {
        return paths.temp().resolve("hub");
    }

    /** Interrumpe lo que esté en curso y borra los temporales. */
    @Override
    public void close() {
        Thread active;
        synchronized (this) {
            closed = true;
            active = running == null ? null : running.thread;
            if (active != null && !running.installing) {
                stop(running, State.CANCELLED);
            }
        }
        try {
            if (active != null) {
                active.join(5_000);
            }
            DataCleaner.deleteInside(paths, root());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "No se pudieron borrar las descargas temporales", e);
        }
    }
}
