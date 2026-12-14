package lab.concurrency.questions;

public final class Q38MonitorOwnershipExample {
    private final Object monitor = new Object();

    private synchronized boolean instanceOwned() {
        return Thread.holdsLock(this);
    }

    private static synchronized boolean classOwned() {
        return Thread.holdsLock(Q38MonitorOwnershipExample.class);
    }

    private boolean privateMonitorOwned() {
        synchronized (monitor) {
            return Thread.holdsLock(monitor);
        }
    }

    public static void main(String[] args) {
        Q38MonitorOwnershipExample example = new Q38MonitorOwnershipExample();
        if (!example.instanceOwned()
                || !classOwned()
                || !example.privateMonitorOwned()
                || Thread.holdsLock(example)) {
            throw new AssertionError("monitor ownership mismatch");
        }
        System.out.println(Thread.holdsLock(example)); // false; monitor released on method return
    }
}
