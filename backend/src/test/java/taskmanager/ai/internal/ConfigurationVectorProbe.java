package taskmanager.ai.internal;

import java.util.UUID;
import org.springframework.context.ApplicationContext;
import taskmanager.ai.AiUseCase;

/** Gives a test of another package the configuration vector of a start (TASK-157, F2), read exactly as the start reads it. */
public final class ConfigurationVectorProbe {
    private ConfigurationVectorProbe() {
    }

    public static String of(ApplicationContext context, UUID companyId, AiUseCase useCase, String language, boolean trial) {
        return context.getBean(AiStore.class).configurationVector(companyId, useCase, language, trial);
    }
}
