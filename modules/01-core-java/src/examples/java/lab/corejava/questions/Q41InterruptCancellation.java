package lab.corejava.questions;

public final class Q41InterruptCancellation {
    private Q41InterruptCancellation() {}

    public static void main(String[] args) {
        Thread.currentThread().interrupt();
        boolean completed = awaitWork(); // false
        boolean restored = Thread.currentThread().isInterrupted(); // true
        Thread.interrupted();
        if (completed || !restored) throw new AssertionError();
        System.out.println(restored); // true
    }

    private static boolean awaitWork() {
        try {
            new java.util.concurrent.CountDownLatch(1).await();
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
