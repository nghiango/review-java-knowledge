package lab.java25boot4.corejava.questions;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Gatherer;

public class Q16CustomGathererFinisherExample {

    /** Groups amounts into batches whose total does not exceed {@code limit}. */
    static Gatherer<Integer, ?, List<Integer>> batchByTotal(int limit, boolean emitTail) {
        return Gatherer.<Integer, List<Integer>, List<Integer>>ofSequential(
                ArrayList::new,
                Gatherer.Integrator.ofGreedy(
                        (batch, amount, downstream) -> {
                            int total = batch.stream().mapToInt(Integer::intValue).sum();
                            if (!batch.isEmpty() && total + amount > limit) {
                                downstream.push(List.copyOf(batch));
                                batch.clear();
                            }
                            batch.add(amount);
                            return true;
                        }),
                (batch, downstream) -> {
                    if (emitTail && !batch.isEmpty()) {
                        downstream.push(List.copyOf(batch));
                    }
                });
    }

    public static void main(String[] args) {
        List<Integer> amounts = List.of(40, 30, 50, 20, 70);

        System.out.println(amounts.stream().gather(batchByTotal(100, true)).toList());
        // [[40, 30], [50, 20], [70]]

        System.out.println(amounts.stream().gather(batchByTotal(100, false)).toList());
        // [[40, 30], [50, 20]] — the trailing batch [70] is lost
    }
}
