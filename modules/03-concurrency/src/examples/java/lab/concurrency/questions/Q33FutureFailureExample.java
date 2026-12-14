package lab.concurrency.questions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class Q33FutureFailureExample {
    private Q33FutureFailureExample() {}

    public static void main(String[] args) throws Exception {
        var failed =
                CompletableFuture.<Integer>failedFuture(new IllegalStateException("unavailable"));
        AtomicInteger observations = new AtomicInteger();
        var observed = failed.whenComplete((value, error) -> observations.incrementAndGet());
        try {
            observed.join();
            throw new AssertionError("failure swallowed");
        } catch (CompletionException exception) {
            if (!(exception.getCause() instanceof IllegalStateException)) {
                throw new AssertionError("wrong cause", exception);
            }
        }
        int recovered = failed.exceptionally(error -> 5).get(2, TimeUnit.SECONDS);
        int handled =
                failed.handle((value, error) -> error == null ? value : 6).get(2, TimeUnit.SECONDS);
        CompletableFuture<Integer> original = new CompletableFuture<>();
        var deadline = original.copy().completeOnTimeout(9, 10, TimeUnit.MILLISECONDS);
        int fallback = deadline.get(2, TimeUnit.SECONDS);
        if (recovered != 5
                || handled != 6
                || fallback != 9
                || observations.get() != 1
                || original.isDone()) {
            throw new AssertionError("wrong completion semantics");
        }
        original.complete(17);
        System.out.println(
                original.get(2, TimeUnit.SECONDS)
                        + ":"
                        + fallback); // 17:9; late source still completes
    }
}
