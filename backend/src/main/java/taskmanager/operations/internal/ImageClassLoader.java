package taskmanager.operations.internal;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * Binds every Spring context of this application to the class loader of the image (TASK-146, finding F6 of the review of
 * TASK-140). Without it a context takes the class loader of the current thread, which in the web process can be the one
 * of the embedded Tomcat or any other loader, and Spring hands that loader to Flyway; the schema check accepts only the
 * loader of the image ({@link SchemaGuard#imageLoader(ClassLoader)}). Registered in META-INF/spring.factories, so it holds
 * for every way a context of this application starts, not only for the entry points of TaskManagerApplication.
 */
public class ImageClassLoader implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        if (!(context instanceof DefaultResourceLoader loader)) {
            throw new IllegalStateException("The context " + context.getClass().getName() + " cannot be bound to the class "
                + "loader of the image; the schema check would refuse its Flyway configuration.");
        }
        loader.setClassLoader(SchemaGuard.imageLoader());
    }
}
