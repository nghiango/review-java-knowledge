package lab.springsecurity.questions;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

public class Q36AsyncSecurityContextInteraction {

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            try {
                setUser("alice");
                Authentication fresh = readInWorker(pool).get(5, TimeUnit.SECONDS);
                System.out.println("Fresh worker: " + fresh); // Fresh worker: null

                // Deliberately reproduce a legacy task that forgot cleanup; never do this in a service.
                pool.submit(() -> setUser("previous-admin")).get(5, TimeUnit.SECONDS);
                Authentication stale = readInWorker(pool).get(5, TimeUnit.SECONDS);
                System.out.println("Reused worker: " + stale.getName()); // Reused worker: previous-admin

                // Remove the contamination before demonstrating normal propagation and cleanup.
                pool.submit(SecurityContextHolder::clearContext).get(5, TimeUnit.SECONDS);
                Executor secured = new DelegatingSecurityContextExecutor(pool);
                Authentication propagated = readInWorker(secured).get(5, TimeUnit.SECONDS);
                System.out.println("Wrapped worker: " + propagated.getName()); // Wrapped worker: alice
                Authentication after = readInWorker(pool).get(5, TimeUnit.SECONDS);
                System.out.println("After wrapper: " + after); // After wrapper: null
            } finally {
                pool.submit(SecurityContextHolder::clearContext).get(5, TimeUnit.SECONDS);
                SecurityContextHolder.clearContext();
            }
        }
    }

    // --8<-- [start:scenario]
    // Request thread is authenticated as alice; worker is a fresh pooled thread.
    // The same lookup happens inside an @Async method on an unwrapped executor.
    static CompletableFuture<Authentication> readInWorker(Executor executor) {
        return CompletableFuture.supplyAsync(
                () -> SecurityContextHolder.getContext().getAuthentication(), executor);
    }
    // --8<-- [end:scenario]

    private static void setUser(String name) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(name, null, List.of()));
        SecurityContextHolder.setContext(context);
    }
}
