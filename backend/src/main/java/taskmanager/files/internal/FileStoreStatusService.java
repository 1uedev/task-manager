package taskmanager.files.internal;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import taskmanager.files.FileStoreStatus;

/** Reads the volume of the file store for the operations view (TASK-133, DEC-163). */
@Component
class FileStoreStatusService implements FileStoreStatus {
    private static final Logger LOG = LoggerFactory.getLogger(FileStoreStatusService.class);
    private final FileStorage storage;

    FileStoreStatusService(FileStorage storage) {
        this.storage = storage;
    }

    @Override
    public Capacity capacity() {
        try {
            FileStorage.Usage usage = storage.usage();
            return new Capacity(true, usage.percentUsed(), usage.usedBytes(), usage.availableBytes(), REFUSE_FROM_PERCENT);
        } catch (IOException | RuntimeException unreadable) {
            LOG.warn("The volume of the file store cannot be read: {}", unreadable.toString());
            return new Capacity(false, 100, 0, 0, REFUSE_FROM_PERCENT);
        }
    }
}
