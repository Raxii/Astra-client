package kaldrun.launcher.data;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/** Impide que dos launchers modifiquen a la vez la misma carpeta de datos. */
public final class InstanceLock implements AutoCloseable {

    private final FileChannel channel;

    private InstanceLock(FileChannel channel) {
        this.channel = channel;
    }

    /** Vacío si ya hay otra instancia abierta. Windows libera el bloqueo aunque el proceso se interrumpa. */
    public static Optional<InstanceLock> acquire(AppPaths paths) throws IOException {
        FileChannel channel = FileChannel.open(paths.root().resolve("launcher.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock lock;
        try {
            lock = channel.tryLock();
        } catch (OverlappingFileLockException e) {
            lock = null;
        }
        if (lock == null) {
            channel.close();
            return Optional.empty();
        }
        return Optional.of(new InstanceLock(channel));
    }

    @Override
    public void close() throws IOException {
        channel.close();
    }
}
