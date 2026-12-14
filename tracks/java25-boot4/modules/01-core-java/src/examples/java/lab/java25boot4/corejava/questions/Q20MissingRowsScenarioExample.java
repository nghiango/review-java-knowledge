package lab.java25boot4.corejava.questions;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;
import java.util.stream.IntStream;

public class Q20MissingRowsScenarioExample {

    /** Refactored export gatherer: the author omitted the finisher. */
    static Gatherer<Integer, ?, List<Integer>> exportBatches(int size) {
        return Gatherer.<Integer, List<Integer>, List<Integer>>ofSequential(
                ArrayList::new,
                Gatherer.Integrator.ofGreedy(
                        (batch, row, downstream) -> {
                            batch.add(row);
                            if (batch.size() == size) {
                                downstream.push(List.copyOf(batch));
                                batch.clear();
                            }
                            return true;
                        }));
    }

    public static void main(String[] args) {
        List<Integer> rows = IntStream.rangeClosed(1, 10_000).boxed().toList();

        int exported =
                rows.stream().gather(exportBatches(500)).mapToInt(List::size).sum();
        System.out.println(exported); // 10000 — 10,000 is a multiple of 500, tests pass

        List<Integer> tuesday = IntStream.rangeClosed(1, 10_003).boxed().toList();
        int tuesdayExported =
                tuesday.stream().gather(exportBatches(500)).mapToInt(List::size).sum();
        System.out.println(tuesdayExported); // 10000 — 3 rows silently missing

        int fixed =
                tuesday.stream().gather(Gatherers.windowFixed(500)).mapToInt(List::size).sum();
        System.out.println(fixed); // 10003
    }
}
