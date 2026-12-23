package lab.concurrency.questions;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Q44: Compare null policy, externally locked traversal, and weakly consistent iteration. */
@SuppressWarnings("UnnecessaryAsync") // The comparison intentionally exercises concurrent-map APIs.
public class Q44ConcurrentMapComparisonExample {
    public static void main(String[] args) {
        Map<String, Integer> synchronizedMap = Collections.synchronizedMap(new HashMap<>());
        synchronizedMap.put(null, 1);
        synchronizedMap.put("invoice", 2);
        synchronized (synchronizedMap) {
            int total = 0;
            for (Integer amount : synchronizedMap.values()) {
                total += amount;
            }
            System.out.println(total); // 3 (all cooperating writers excluded during iteration)
        }
        var concurrentMap = new ConcurrentHashMap<String, Integer>();
        concurrentMap.put("invoice", 2);
        var iterator = concurrentMap.entrySet().iterator();
        concurrentMap.put("other", 3);
        while (iterator.hasNext()) {
            iterator.next(); // No ConcurrentModificationException; no snapshot guarantee.
        }
        System.out.println(concurrentMap.merge("invoice", 5, Integer::sum)); // 7
        try {
            concurrentMap.put("invalid", null);
            throw new AssertionError("Expected null rejection");
        } catch (NullPointerException expected) {
            System.out.println("null rejected"); // null rejected (keys also cannot be null)
        }
    }
}
