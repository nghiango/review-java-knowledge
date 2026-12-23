package lab.concurrency.questions;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Q40: Observe lazy per-thread initialization, null bindings, removal, and isolation. */
public class Q40ThreadLocalInternalsExample {
    public static void main(String[] args) throws Exception {
        var allocations = new AtomicInteger();
        ThreadLocal<String> context = ThreadLocal.withInitial(
                () -> "context-" + allocations.incrementAndGet());
        try (var worker = Executors.newSingleThreadExecutor()) {
            System.out.println(allocations.get()); // 0 (supplier is lazy)
            System.out.println(context.get()); // context-1
            context.set(null);
            System.out.println(context.get()); // null (does not invoke supplier)
            context.remove();
            System.out.println(context.get()); // context-2 (initialized again)
            var isolated = worker.submit(() -> {
                try {
                    return context.get();
                } finally {
                    context.remove();
                }
            });
            System.out.println(isolated.get(5, TimeUnit.SECONDS)); // context-3
            System.out.println(context.get()); // context-2 (unchanged on caller)
        } finally {
            context.remove();
        }
    }
}
