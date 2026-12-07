package lab.corejava.questions;

public final class Q68StreamSourcesAndPrefixes {
    private Q68StreamSourcesAndPrefixes() {}

    public static void main(String[] args) throws Exception {
        var values = java.util.List.of(1, 2, 0, 3);
        var prefix = values.stream().takeWhile(n -> n > 0).toList(); // [1, 2]
        var filtered = values.stream().filter(n -> n > 0).toList(); // [1, 2, 3]
        var suffix = values.stream().dropWhile(n -> n > 0).toList(); // [0, 3]
        var generated = java.util.stream.Stream.iterate(0, n -> n < 3, n -> n + 1).toList();
        long absent = java.util.stream.Stream.ofNullable(null).count(); // 0
        System.out.println(prefix); // [1, 2]
        if (prefix.size() != 2
                || filtered.size() != 3
                || !suffix.equals(java.util.List.of(0, 3))
                || generated.size() != 3
                || absent != 0) throw new AssertionError();
    }
}
