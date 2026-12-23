package lab.concurrency.questions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Q42: A TaskDecorator-like executor captures at submission and restores even for inline tasks. */
public class Q42AsyncContextExecutorExample {
    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    private static void install(String value) {
        if (value == null) {
            REQUEST_ID.remove();
        } else {
            REQUEST_ID.set(value);
        }
    }

    private static Executor contextual(Executor delegate) {
        return task -> {
            String captured = REQUEST_ID.get();
            delegate.execute(() -> {
                String previous = REQUEST_ID.get();
                install(captured);
                try {
                    task.run();
                } finally {
                    install(previous);
                }
            });
        };
    }

    public static void main(String[] args) throws Exception {
        try (var worker = Executors.newSingleThreadExecutor()) {
            Executor decorated = contextual(worker);
            REQUEST_ID.set("request-42");
            try {
                var result = CompletableFuture.supplyAsync(REQUEST_ID::get, decorated);
                System.out.println(result.get(5, TimeUnit.SECONDS)); // request-42
                System.out.println(worker.submit(REQUEST_ID::get).get(5, TimeUnit.SECONDS)); // null
                contextual(Runnable::run).execute(() -> REQUEST_ID.set("nested"));
                System.out.println(REQUEST_ID.get()); // request-42 (inline restoration)
            } finally {
                REQUEST_ID.remove();
            }
            var empty = CompletableFuture.supplyAsync(REQUEST_ID::get, decorated);
            System.out.println(empty.get(5, TimeUnit.SECONDS)); // null (absent snapshot)
        }
    }
}
