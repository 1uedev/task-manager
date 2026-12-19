package taskmanager.files.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import taskmanager.platform.ApiProblemException;

/** TASK-133: an image of the wiki is refused with 507 and its own code when the file store is full, before any row. */
class ImageStoreServiceTest {
    private final FileStorage storage = mock(FileStorage.class);
    private final JdbcClient jdbc = mock(JdbcClient.class);
    private final ImageStoreService service = new ImageStoreService(storage, jdbc, Clock.systemUTC());

    private void store() {
        service.store(UUID.randomUUID(), "wiki", 10, new ByteArrayInputStream(new byte[10]), UUID.randomUUID());
    }

    @Test
    void aFullStoreAnswers507WithItsOwnCodeAndNoRow() throws Exception {
        when(storage.stage(any(), anyLong())).thenThrow(new FileStorage.StorageFull(93, 90));
        ApiProblemException refused = assertThrows(ApiProblemException.class, this::store);
        assertEquals(507, refused.status());
        assertEquals("image.storage_full", refused.code());
        verifyNoInteractions(jdbc);
        verify(storage, never()).store(any(), any());
    }

    @Test
    void aStoreThatCannotBeWrittenStaysARetryableOutageAndNotAFullStore() throws Exception {
        when(storage.stage(any(), anyLong())).thenThrow(new IOException("disk failure"));
        ApiProblemException refused = assertThrows(ApiProblemException.class, this::store);
        assertEquals(503, refused.status());
        verifyNoInteractions(jdbc);
    }
}
