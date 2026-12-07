package lab.corejava.questions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SequencedCollection;
import java.util.SequencedMap;
import java.util.SequencedSet;

@SuppressWarnings("unused")
public final class Q25SequencedCollectionsExample {
    private Q25SequencedCollectionsExample() {}

    public static void main(String[] args) {
        // SequencedCollection: well-defined first and last elements
        SequencedCollection<String> deque = new ArrayDeque<>(List.of("alpha", "beta", "gamma"));
        String first = deque.getFirst(); // "alpha"
        String last = deque.getLast(); // "gamma"

        deque.addFirst("zero");
        deque.addLast("omega");

        // reversed() view - operates in reverse order without copying underlying elements
        SequencedCollection<String> reversed = deque.reversed();
        String revFirst = reversed.getFirst(); // "omega"

        // SequencedSet
        SequencedSet<Integer> set = new LinkedHashSet<>(List.of(1, 2, 3));
        set.addFirst(0); // [0, 1, 2, 3]
        set.addLast(4); // [0, 1, 2, 3, 4]

        // SequencedMap
        SequencedMap<String, Integer> map = new LinkedHashMap<>();
        map.putLast("one", 1);
        map.putLast("two", 2);
        map.putFirst("zero", 0);

        String firstKey = map.firstEntry().getKey(); // "zero"
        String lastKey = map.lastEntry().getKey(); // "two"
        SequencedMap<String, Integer> reversedMap = map.reversed();
        String revKey = reversedMap.firstEntry().getKey(); // "two"
        if (!first.equals("alpha")
                || !last.equals("gamma")
                || !revFirst.equals("omega")
                || !firstKey.equals("zero")
                || !lastKey.equals("two")
                || !revKey.equals("two")) {
            throw new AssertionError();
        }

        List<String> original = new ArrayList<>(List.of("a", "b", "c"));
        List<String> reverseView = original.reversed(); // [c, b, a]
        List<String> snapshot = List.copyOf(reverseView); // Independent shallow snapshot [c, b, a]
        reverseView.addFirst("z"); // Original is now [a, b, c, z]
        if (!original.equals(List.of("a", "b", "c", "z"))) throw new AssertionError();
        original.addFirst("x"); // Reverse view is now [z, c, b, a, x]
        if (!reverseView.equals(List.of("z", "c", "b", "a", "x"))) throw new AssertionError();
        String removed = reverseView.removeLast(); // "x": removes the original's first element
        System.out.println(original); // [a, b, c, z]
        System.out.println(reverseView); // [z, c, b, a]
        System.out.println(snapshot); // [c, b, a]: does not reflect later structural changes
        if (!removed.equals("x")
                || !original.equals(List.of("a", "b", "c", "z"))
                || !snapshot.equals(List.of("c", "b", "a"))) {
            throw new AssertionError();
        }

        reversedMap.putFirst("three", 3); // Original map order becomes [zero, one, two, three]
        if (!map.lastEntry().getKey().equals("three")) throw new AssertionError();
        System.out.println(map.sequencedKeySet()); // [zero, one, two, three]

        boolean mutationRejected = false;
        try {
            List.of("a", "b").reversed().addFirst("x"); // Throws UnsupportedOperationException
        } catch (UnsupportedOperationException expected) {
            mutationRejected = true;
        }
        if (!mutationRejected) throw new AssertionError();
    }
}
