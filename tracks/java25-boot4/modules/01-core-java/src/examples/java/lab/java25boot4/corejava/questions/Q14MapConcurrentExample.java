package lab.java25boot4.corejava.questions;

import java.util.List;
import java.util.stream.Gatherers;

public class Q14MapConcurrentExample {

    public static void main(String[] args) {
        List<String> results =
                List.of(3, 1, 2).stream()
                        .gather(
                                Gatherers.mapConcurrent(
                                        2,
                                        id -> {
                                            sleep(id * 50L); // id 3 finishes last
                                            return id + ":" + Thread.currentThread().isVirtual();
                                        }))
                        .toList();

        System.out.println(results); // [3:true, 1:true, 2:true] — encounter order kept
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
