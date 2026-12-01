package taskmanager.assist;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * TASK-148, F2: holds one SQL statement of a request right after it was executed, without a hook in the product code. The data
 * source of the test context hands out connections whose prepared statements, when armed and when their SQL matches, wait after
 * {@code executeQuery} until the test releases them. Under {@code READ COMMITTED} every statement reads its own state of the
 * database, so a save the test commits while the statement is held is visible to every later statement of the same transaction
 * and to none before. Without an armed test the data source works unchanged.
 */
public class HeldStatements implements BeanPostProcessor {
    private static volatile Predicate<String> armed;
    private static volatile CountDownLatch held = new CountDownLatch(0);
    private static volatile CountDownLatch release = new CountDownLatch(0);
    private static volatile String heldSql;

    /** Holds the next statement whose SQL matches, once. */
    public static void arm(Predicate<String> sql) {
        held = new CountDownLatch(1);
        release = new CountDownLatch(1);
        heldSql = null;
        armed = sql;
    }

    /** Waits until a statement is held and returns its SQL; fails after 10 seconds. */
    public static String awaitHeld() throws InterruptedException {
        if (!held.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("no statement was held");
        }
        return heldSql;
    }

    /** Lets the held statement go on. */
    public static void release() {
        armed = null;
        release.countDown();
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof DataSource real) {
            return proxy(DataSource.class, real, (method, args, result) -> result instanceof Connection connection
                ? proxy(Connection.class, connection, HeldStatements::statement) : result);
        }
        return bean;
    }

    private static Object statement(java.lang.reflect.Method method, Object[] args, Object result) {
        if (result instanceof PreparedStatement statement && "prepareStatement".equals(method.getName()) && args != null
                && args.length > 0 && args[0] instanceof String sql) {
            return proxy(PreparedStatement.class, statement, (m, a, r) -> {
                if ("executeQuery".equals(m.getName()) && (a == null || a.length == 0)) {
                    hold(sql);
                }
                return r;
            });
        }
        return result;
    }

    private static void hold(String sql) {
        Predicate<String> predicate = armed;
        if (predicate == null || !predicate.test(sql)) {
            return;
        }
        synchronized (HeldStatements.class) {
            if (armed != predicate) {
                return;
            }
            armed = null;
        }
        heldSql = sql;
        CountDownLatch waiting = release;
        held.countDown();
        try {
            if (!waiting.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the held statement was never released");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private interface After {
        Object apply(java.lang.reflect.Method method, Object[] args, Object result) throws Exception;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, T real, After after) {
        InvocationHandler handler = (self, method, args) -> {
            Object result;
            try {
                result = method.invoke(real, args);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
            return after.apply(method, args, result);
        };
        return (T) Proxy.newProxyInstance(HeldStatements.class.getClassLoader(), new Class<?>[] { type }, handler);
    }
}
