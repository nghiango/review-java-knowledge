package lab.corejava.questions;

public final class Q39OptionalFallback {
    private Q39OptionalFallback() {}

    public static void main(String[] args) {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var present = java.util.Optional.of("cached");
        System.out.println(present.orElse(fallback(calls))); // "cached"
        System.out.println(calls.get()); // 1
        System.out.println(present.orElseGet(() -> fallback(calls))); // "cached"
        System.out.println(calls.get()); // 1
        if (calls.get() != 1) throw new AssertionError();
    }

    private static String fallback(java.util.concurrent.atomic.AtomicInteger calls) {
        calls.incrementAndGet();
        return "loaded";
    }
}
