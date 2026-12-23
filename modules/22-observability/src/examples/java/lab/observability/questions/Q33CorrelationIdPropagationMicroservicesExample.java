package lab.observability.questions;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.MDC;

/**
 * Q33: How do you propagate correlation IDs between microservices?
 *
 * <p>Demonstrates the full lifecycle: an inbound filter reads {@code X-Correlation-ID} (or
 * generates one), stores it in MDC inside try/finally, an outbound client injects it as a header,
 * and an async handoff carries the MDC snapshot across a thread pool. Unlike {@code traceparent},
 * the correlation ID is a business convention, not a W3C standard.</p>
 */
public class Q33CorrelationIdPropagationMicroservicesExample {

    static final String CORRELATION_HEADER = "X-Correlation-ID";
    static final String MDC_KEY = "correlationId";

    /** Inbound edge filter: honor upstream ID or mint a new one; always clean MDC. */
    static String inboundFilter(Map<String, String> requestHeaders, Runnable handler) {
        String correlationId =
                requestHeaders.getOrDefault(CORRELATION_HEADER, UUID.randomUUID().toString());
        MDC.put(MDC_KEY, correlationId);
        try {
            handler.run();
        } finally {
            MDC.remove(MDC_KEY); // finally: pooled threads must not leak context
        }
        return correlationId;
    }

    /** Outbound client (RestClient/WebClient interceptor): re-inject MDC value as a header. */
    static Map<String, String> injectOutbound(Map<String, String> outboundHeaders) {
        String correlationId = MDC.get(MDC_KEY);
        if (correlationId != null) {
            outboundHeaders.put(CORRELATION_HEADER, correlationId);
        }
        return outboundHeaders;
    }

    /** Async handoff: wrap the task so the worker thread sees the caller's MDC. */
    static Runnable decorate(Runnable task) {
        Map<String, String> snapshot = MDC.getCopyOfContextMap();
        return () -> {
            if (snapshot != null) {
                MDC.setContextMap(snapshot);
            }
            try {
                task.run();
            } finally {
                MDC.clear();
            }
        };
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> inboundHeaders = Map.of(CORRELATION_HEADER, "corr-order-4711");
        Map<String, String> outboundHeaders = new HashMap<>();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<String> workerCorrelation = new AtomicReference<>();

        String seen =
                inboundFilter(
                        inboundHeaders,
                        () -> {
                            injectOutbound(outboundHeaders); // inside handler: MDC is populated
                            try {
                                pool.submit(decorate(() -> workerCorrelation.set(MDC.get(MDC_KEY))))
                                        .get(); // wait so the demo observes the worker's MDC value
                            } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
                                throw new IllegalStateException(e);
                            }
                        });
        pool.shutdown();

        boolean honoredUpstream = "corr-order-4711".equals(seen); // true
        boolean headerInjected = "corr-order-4711".equals(outboundHeaders.get(CORRELATION_HEADER)); // true
        boolean propagatedToAsync = "corr-order-4711".equals(workerCorrelation.get()); // true
        boolean mdcCleanedUp = MDC.get(MDC_KEY) == null; // true

        System.out.println("upstream correlation honored: " + honoredUpstream); // true
        System.out.println("outbound header injected: " + headerInjected); // true
        System.out.println("async handoff preserved: " + propagatedToAsync); // true
        System.out.println("MDC cleaned in finally: " + mdcCleanedUp); // true
    }
}
