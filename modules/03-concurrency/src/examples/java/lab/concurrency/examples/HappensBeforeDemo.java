package lab.concurrency.examples;

public final class HappensBeforeDemo {

    private HappensBeforeDemo() {}

    // Shared plain fields: visibility relies entirely on happens-before edges.
    private int x;
    private int y;
    private volatile boolean flag;
    private final Object lock = new Object();

    // Rule 1. Program order: statements in one thread execute in order for that thread.
    static void programOrder() {
        int a = 1;
        int b = a + 1; // a = 1 happens-before this read -> b is always 2
        System.out.println("programOrder b=" + b); // 2
    }

    // Rule 2. Monitor lock: unlock(m) happens-before every subsequent lock(m).
    void monitorLock() throws InterruptedException {
        Thread writer =
                new Thread(
                        () -> {
                            synchronized (lock) {
                                x = 42; // write inside critical section
                            } // unlock(lock) hb next lock(lock)
                        });
        writer.start();
        writer.join();
        synchronized (lock) {
            System.out.println("monitorLock x=" + x); // 42 (guaranteed visible)
        }
    }

    // Rule 3. Volatile: write to a volatile field happens-before every read of that field.
    void volatileFlag() throws InterruptedException {
        Thread writer =
                new Thread(
                        () -> {
                            x = 42;          // 1) plain write
                            flag = true;     // 2) volatile write hb any read of flag
                        });
        writer.start();
        writer.join();
        if (flag) {                          // volatile read
            System.out.println("volatileFlag x=" + x); // 42: the plain write in step 1 is visible
        }
    }

    // Rule 4. Thread start: Thread.start() happens-before every action in the started thread.
    void threadStart() throws InterruptedException {
        x = 42; // written before start()
        Thread t =
                new Thread(
                        () -> System.out.println("threadStart x=" + x)); // 42 (guaranteed)
        t.start();
        t.join();
    }

    // Rule 5. Thread join: all actions in a thread happen-before join() returning.
    void threadJoin() throws InterruptedException {
        Thread t =
                new Thread(
                        () -> {
                            y = 7; // action inside the thread
                        });
        t.start();
        t.join();                        // join() returns => y = 7 is visible here
        System.out.println("threadJoin y=" + y); // 7 (guaranteed)
    }

    // Rule 6. Transitivity: chained edges compose across threads.
    void transitivity() throws InterruptedException {
        Thread t1 =
                new Thread(
                        () -> {
                            synchronized (lock) {
                                x = 1; // (a) write x
                            }          // (b) unlock hb lock in t2 (rule 2)
                        });
        Thread t2 =
                new Thread(
                        () -> {
                            synchronized (lock) { // sees x = 1 via (b)
                                y = x + 1;        // (c) write y inside t2
                            }
                        });
        t1.start();
        t2.start();
        t2.join(); // join hb this read (rule 5)
        // Chain: (a) hb (b) hb (c) hb join-return => both writes visible here.
        System.out.println("transitivity x=" + x + ", y=" + y); // 1, 2 (guaranteed)
    }

    public static void main(String[] args) throws InterruptedException {
        programOrder();
        HappensBeforeDemo demo = new HappensBeforeDemo();
        demo.monitorLock();
        demo.volatileFlag();
        demo.threadStart();
        demo.threadJoin();
        demo.transitivity();
    }
}
