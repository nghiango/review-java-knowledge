package lab.concurrency.questions;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

public final class Q37PerKeyMetricsExample {
    private Q37PerKeyMetricsExample() {}

    public static void main(String[] args) throws Exception {
        ConcurrentHashMap<String, LongAdder> counts = new ConcurrentHashMap<>();
        var executor = Executors.newFixedThreadPool(4);
        try (AutoCloseable cleanup =
                () -> {
                    executor.shutdownNow();
                    if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                        throw new AssertionError("writers did not stop");
                    }
                }) {
            ArrayList<Future<?>> tasks = new ArrayList<>();
            for (int worker = 0; worker < 4; worker++) {
                tasks.add(
                        executor.submit(
                                () -> {
                                    for (int i = 0; i < 1_000; i++) {
                                        counts.computeIfAbsent("tenant", key -> new LongAdder())
                                                .increment();
                                    }
                                }));
            }
            for (Future<?> task : tasks) {
                task.get(2, TimeUnit.SECONDS);
            }
            Map<String, Long> snapshot = Map.of("tenant", counts.get("tenant").sum());
            if (snapshot.get("tenant") != 4_000) {
                throw new AssertionError("lost increments");
            }
            System.out.println(snapshot.get("tenant")); // 4000; exact after all writers finish
        }
    }
}
