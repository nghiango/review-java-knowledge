package lab.observability.questions;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

public class Q36MdcPooledWorkerOutputExample {

    private static final Logger LOG =
            (Logger) LoggerFactory.getLogger(Q36MdcPooledWorkerOutputExample.class);

    public static void main(String[] args) throws Exception {
        configureLogging();
        try {
            freshPool(); // logs "jobId=" (absent key)
            try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
                // Deliberately simulate a previous task that omitted cleanup.
                pool.submit(() -> MDC.put("jobId", "previous-job")).get(5, TimeUnit.SECONDS);
                MDC.put("jobId", "42");
                pool.submit(() -> LOG.info("Processing job")).get(5, TimeUnit.SECONDS);
                // logs "jobId=previous-job" (silent mis-correlation)

                TaskDecorator decorator = mdcDecorator();
                pool.submit(decorator.decorate(() -> LOG.info("Processing job")))
                        .get(5, TimeUnit.SECONDS); // logs "jobId=42"
                pool.submit(() -> LOG.info("After cleanup"))
                        .get(5, TimeUnit.SECONDS); // logs "jobId=" (worker cleared)
            }
        } finally {
            MDC.clear();
            LOG.detachAndStopAllAppenders();
        }
    }

    private static void freshPool() throws Exception {
        // --8<-- [start:predict]
        MDC.put("jobId", "42");
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            pool.submit(() -> LOG.info("Processing job")).get(5, TimeUnit.SECONDS);
        } finally {
            MDC.clear();
        }
        // --8<-- [end:predict]
    }

    private static TaskDecorator mdcDecorator() {
        return task -> {
            Map<String, String> captured = MDC.getCopyOfContextMap();
            return () -> {
                try {
                    if (captured == null) {
                        MDC.clear();
                    } else {
                        MDC.setContextMap(captured);
                    }
                    task.run();
                } finally {
                    MDC.clear();
                }
            };
        };
    }

    private static void configureLogging() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        PatternLayoutEncoder encoder = new PatternLayoutEncoder();
        encoder.setContext(context);
        // Correlation-only layout keeps the predicted output independent of timestamps/threads.
        encoder.setPattern("jobId=%X{jobId}%n");
        encoder.start();
        ConsoleAppender<ILoggingEvent> appender = new ConsoleAppender<>();
        appender.setContext(context);
        appender.setEncoder(encoder);
        appender.start();
        LOG.setAdditive(false);
        LOG.setLevel(ch.qos.logback.classic.Level.INFO);
        LOG.addAppender(appender);
    }
}
