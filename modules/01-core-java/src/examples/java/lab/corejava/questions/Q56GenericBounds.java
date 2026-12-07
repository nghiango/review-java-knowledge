package lab.corejava.questions;

public final class Q56GenericBounds {
    private Q56GenericBounds() {}

    public static void main(String[] args) throws Exception {
        var ids = java.util.List.of(4, 2, 9);
        int max = maximum(ids); // 9
        java.util.List<? extends Number> numbers = ids;
        Number first = numbers.getFirst(); // 4
        System.out.println(max); // 9
        if (max != 9 || first.intValue() != 4) throw new AssertionError();
    }

    private static <T extends Comparable<? super T>> T maximum(java.util.List<T> values) {
        return values.stream().max(java.util.Comparator.naturalOrder()).orElseThrow();
    }
}
