package lab.corejava.questions;

public final class Q40StreamOwnership {
    private Q40StreamOwnership() {}

    public static void main(String[] args) {
        var closed = new java.util.concurrent.atomic.AtomicBoolean();
        try (var lines = java.util.stream.Stream.of("row").onClose(() -> closed.set(true))) {
            long count = lines.count(); // 1
            if (count != 1 || closed.get()) throw new AssertionError();
        }
        System.out.println(closed.get()); // true
        if (!closed.get()) throw new AssertionError();
    }
}
