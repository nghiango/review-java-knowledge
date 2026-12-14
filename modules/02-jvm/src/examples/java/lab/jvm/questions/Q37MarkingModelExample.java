package lab.jvm.questions;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Q37MarkingModelExample {
    private Q37MarkingModelExample() {}

    public static void main(String[] args) {
        Map<String, List<String>> graph =
                Map.of(
                        "root",
                        List.of("invoice"),
                        "invoice",
                        List.of("line"),
                        "line",
                        List.of(),
                        "cycleA",
                        List.of("cycleB"),
                        "cycleB",
                        List.of("cycleA"));
        Set<String> discovered = new HashSet<>();
        Set<String> black = new HashSet<>();
        ArrayDeque<String> grey = new ArrayDeque<>();
        discovered.add("root");
        grey.add("root");
        while (!grey.isEmpty()) {
            String node = grey.removeFirst();
            for (String child : graph.get(node)) {
                if (discovered.add(child)) {
                    grey.addLast(child);
                }
            }
            black.add(node);
        }
        if (!black.equals(Set.of("root", "invoice", "line"))) {
            throw new AssertionError("incorrect reachable set");
        }
        System.out.println(
                black.size()); // 3; unreachable cycle stays white in this sequential model
    }
}
