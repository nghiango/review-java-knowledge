package lab.concurrency.questions;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Q39: Protect a stock check and reservation with the same monitor. */
public class Q39AtomicCheckThenActExample {
    private int remaining = 1;

    public synchronized boolean reserve() {
        if (remaining == 0) {
            return false;
        }
        remaining--;
        return true;
    }

    public static void main(String[] args) throws Exception {
        var stock = new Q39AtomicCheckThenActExample();
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(stock::reserve);
            var second = workers.submit(stock::reserve);
            int accepted = (first.get(5, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(5, TimeUnit.SECONDS) ? 1 : 0);
            System.out.println(accepted); // 1 (winner is unspecified)
        }
    }
}
