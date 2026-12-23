package lab.concurrency.questions;

import java.util.ArrayList;
import java.util.List;

/** Q43: Compare reduction and encounter-order contracts, not wall-clock speed. */
public class Q43ParallelStreamTradeoffsExample {
    public static void main(String[] args) {
        List<Integer> invoiceAmounts = List.of(30, 10, 20);
        int sequential = invoiceAmounts.stream().mapToInt(Integer::intValue).sum();
        int parallel = invoiceAmounts.parallelStream().mapToInt(Integer::intValue).sum();
        System.out.println(sequential == parallel); // true (associative reduction)
        List<Integer> ordered = new ArrayList<>();
        // forEachOrdered serializes actions in encounter order; upstream work may be parallel.
        invoiceAmounts.parallelStream().forEachOrdered(ordered::add);
        System.out.println(ordered); // [30, 10, 20] (not sorted order)
        System.out.println(invoiceAmounts.parallelStream().map(n -> n * 2).toList()); // [60, 20, 40]
        // No blocking I/O, shared-lock dependency, or benchmark claim is hidden in the lambdas.
    }
}
