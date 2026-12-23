package lab.concurrency.questions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Q41: Parent removal does not clear the binding copied into a lazily created pool worker. */
public class Q41ThreadLocalRetentionExample {
    public static void main(String[] args) throws Exception {
        var context = new InheritableThreadLocal<String>();
        var parentCleared = new CountDownLatch(1);
        try (var worker = Executors.newSingleThreadExecutor()) {
            context.set("tenant-a");
            try {
                var inherited = worker.submit(() -> {
                    try {
                        if (!parentCleared.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Parent did not release task");
                        }
                        return context.get();
                    } finally {
                        context.remove();
                    }
                });
                context.remove();
                parentCleared.countDown();
                System.out.println(inherited.get(5, TimeUnit.SECONDS)); // tenant-a
                System.out.println(worker.submit(context::get).get(5, TimeUnit.SECONDS)); // null
                worker.submit(context::remove).get(5, TimeUnit.SECONDS);
            } finally {
                context.remove();
                parentCleared.countDown();
            }
        }
    }
}
