package lab.corejava.questions;

public final class Q64SafePublication {
    private Q64SafePublication() {}

    public static void main(String[] args) throws Exception {
        var publisher = new Publisher();
        publisher.publish(new Snapshot(5000));
        Snapshot observed = publisher.current();
        System.out.println(observed.timeout()); // 5000
        if (observed.timeout() != 5000) throw new AssertionError();
    }

    private record Snapshot(int timeout) {}

    private static final class Publisher {
        private volatile Snapshot snapshot;

        void publish(Snapshot value) {
            snapshot = value;
        }

        Snapshot current() {
            return snapshot;
        }
    }
}
