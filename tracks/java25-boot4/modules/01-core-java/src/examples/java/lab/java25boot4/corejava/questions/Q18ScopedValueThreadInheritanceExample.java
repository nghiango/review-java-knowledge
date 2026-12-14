package lab.java25boot4.corejava.questions;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;

public class Q18ScopedValueThreadInheritanceExample {

    private static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

    public static void main(String[] args) throws Exception {
        ScopedValue.where(REQUEST_ID, "req-7")
                .call(
                        () -> {
                            System.out.println(REQUEST_ID.isBound()); // true

                            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                                boolean seenByTask = executor.submit(REQUEST_ID::isBound).get();
                                System.out.println(seenByTask); // false — executors do not inherit

                                String passed = REQUEST_ID.get();
                                String explicit =
                                        executor.submit(
                                                        () ->
                                                                ScopedValue.where(REQUEST_ID, passed)
                                                                        .call(REQUEST_ID::get))
                                                .get();
                                System.out.println(explicit); // "req-7" — rebound explicitly
                            } catch (ExecutionException e) {
                                throw new IllegalStateException(e);
                            }
                            return null;
                        });
    }
}
