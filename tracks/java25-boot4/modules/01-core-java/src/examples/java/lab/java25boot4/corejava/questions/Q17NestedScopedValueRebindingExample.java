package lab.java25boot4.corejava.questions;

import java.util.NoSuchElementException;

public class Q17NestedScopedValueRebindingExample {

    private static final ScopedValue<String> TENANT = ScopedValue.newInstance();

    public static void main(String[] args) {
        ScopedValue.where(TENANT, "acme")
                .run(
                        () -> {
                            System.out.println(TENANT.get()); // "acme"
                            ScopedValue.where(TENANT, "audit")
                                    .run(() -> System.out.println(TENANT.get())); // "audit"
                            System.out.println(TENANT.get()); // "acme" — outer binding restored
                        });

        System.out.println(TENANT.orElse("none")); // "none"
        try {
            TENANT.get();
        } catch (NoSuchElementException e) {
            System.out.println("unbound read fails"); // "unbound read fails"
        }
    }
}
