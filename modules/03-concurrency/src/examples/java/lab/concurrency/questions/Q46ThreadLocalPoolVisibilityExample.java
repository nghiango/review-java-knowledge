package lab.concurrency.questions;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Q46: A pooled worker never sees the submitting thread's ThreadLocal; stale values, creation-time
 * inheritance snapshots, and the capture/restore fix are shown in order. `ScopedValue` (still a
 * preview API on JDK 21) adds structured, per-thread scoping: a binding lives only inside
 * `ScopedValue.where(...)`, so pool tasks outside that scope cannot observe or leak it. */
public class Q46ThreadLocalPoolVisibilityExample {

    private static final ThreadLocal<String> PLAIN = new ThreadLocal<>();
    private static final ThreadLocal<String> INHERITED = new InheritableThreadLocal<>();

    public static void main(String[] args) throws Exception {
        plainThreadLocal();
        inheritableSnapshot();
        captureAndRestoreFix();
    }

    private static void plainThreadLocal() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            pool.submit(() -> null).get(5, TimeUnit.SECONDS); // create the worker first

            // --8<-- [start:predict]
            PLAIN.set("tenant-a");
            var seen = pool.submit(PLAIN::get).get(5, TimeUnit.SECONDS);
            // --8<-- [end:predict]
            System.out.println(seen); // null (the worker reads its own ThreadLocalMap)

            // A previous task that forgot remove() poisons the reused worker.
            pool.submit(() -> {
                        PLAIN.set("tenant-leak");
                        return null;
                    })
                    .get(5, TimeUnit.SECONDS);
            System.out.println(pool.submit(PLAIN::get).get(5, TimeUnit.SECONDS)); // tenant-leak (stale)

            PLAIN.remove(); // clears only the SUBMITTING thread's map
            System.out.println(pool.submit(PLAIN::get).get(5, TimeUnit.SECONDS)); // tenant-leak
            pool.submit(() -> {
                        PLAIN.remove();
                        return null;
                    })
                    .get(5, TimeUnit.SECONDS);
        }
    }

    private static void inheritableSnapshot() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            pool.submit(() -> null).get(5, TimeUnit.SECONDS); // worker constructed before any set
            INHERITED.set("tenant-a");
            // Inherited bindings are copied at thread construction, not at task submission.
            System.out.println(pool.submit(INHERITED::get).get(5, TimeUnit.SECONDS)); // null

            INHERITED.set("tenant-b");
            try (ExecutorService late = Executors.newSingleThreadExecutor()) {
                // This worker is created after the parent set a value: it inherits that snapshot...
                System.out.println(late.submit(INHERITED::get).get(5, TimeUnit.SECONDS)); // tenant-b
                INHERITED.set("tenant-c");
                // ...and never observes later updates to the parent's binding.
                System.out.println(late.submit(INHERITED::get).get(5, TimeUnit.SECONDS)); // tenant-b
            }
        } finally {
            INHERITED.remove();
        }
    }

    private static void captureAndRestoreFix() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            PLAIN.set("tenant-a");
            var captured = PLAIN.get(); // snapshot on the SUBMITTING thread, not inside the task
            var fixed = pool.submit(() -> {
                        var previous = PLAIN.get();
                        PLAIN.set(captured);
                        try {
                            return PLAIN.get();
                        } finally {
                            if (previous == null) {
                                PLAIN.remove();
                            } else {
                                PLAIN.set(previous); // restore, do not blindly clear
                            }
                        }
                    })
                    .get(5, TimeUnit.SECONDS);
            System.out.println(fixed); // tenant-a
            System.out.println(pool.submit(PLAIN::get).get(5, TimeUnit.SECONDS)); // null (restored)
        } finally {
            PLAIN.remove();
        }
    }
}
