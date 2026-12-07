package lab.corejava.questions;

public final class Q35CleanupBoundaries {
    private Q35CleanupBoundaries() {}

    public static void main(String[] args) {
        var events = new java.util.ArrayList<String>();
        final var owned = new Resource(events);
        try (owned) {
            events.add("body");
        }
        System.out.println(events); // [body, close]
        if (!events.equals(java.util.List.of("body", "close"))) throw new AssertionError(events);
    }

    private record Resource(java.util.List<String> events) implements AutoCloseable {
        @Override
        public void close() {
            events.add("close");
        }
    }
}
