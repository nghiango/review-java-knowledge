package lab.java25boot4.corejava.questions;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Gatherers;
import java.util.stream.IntStream;

public class Q19BatchingLoopMigrationExample {

    /** Legacy Java 21 batching: flushes only when a batch is full. */
    static List<List<Integer>> legacyBatches(List<Integer> rows, int size) {
        List<List<Integer>> batches = new ArrayList<>();
        List<Integer> current = new ArrayList<>();
        for (Integer row : rows) {
            current.add(row);
            if (current.size() == size) {
                batches.add(List.copyOf(current));
                current.clear();
            }
        }
        return batches; // no flush of the final partial batch
    }

    static List<List<Integer>> gathererBatches(List<Integer> rows, int size) {
        return rows.stream().gather(Gatherers.windowFixed(size)).toList();
    }

    static int rowCount(List<List<Integer>> batches) {
        return batches.stream().mapToInt(List::size).sum();
    }

    public static void main(String[] args) {
        List<Integer> rows = IntStream.rangeClosed(1, 10).boxed().toList();

        System.out.println(rowCount(legacyBatches(rows, 4))); // 8
        System.out.println(rowCount(gathererBatches(rows, 4))); // 10
        System.out.println(gathererBatches(rows, 4).getLast()); // [9, 10]

        // Characterization check to run before deleting the legacy loop:
        System.out.println(legacyBatches(rows, 5).equals(gathererBatches(rows, 5))); // true
        System.out.println(legacyBatches(rows, 4).equals(gathererBatches(rows, 4))); // false
    }
}
