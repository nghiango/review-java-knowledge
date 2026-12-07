package lab.corejava.questions;

public final class Q70OrderAndPrimitiveStreams {
    private Q70OrderAndPrimitiveStreams() {}

    public static void main(String[] args) throws Exception {
        var values = java.util.List.of(3, 1, 2);
        int first = values.parallelStream().findFirst().orElseThrow(); // 3, not minimum
        var ordered = new java.util.ArrayList<Integer>();
        values.parallelStream().forEachOrdered(ordered::add);
        var stats = values.stream().mapToInt(Integer::intValue).summaryStatistics();
        long expanded =
                values.stream()
                        .<Integer>mapMulti(
                                (n, out) -> {
                                    out.accept(n);
                                    out.accept(n);
                                })
                        .count(); // 6
        System.out.println(stats.getSum()); // 6
        if (first != 3 || !ordered.equals(values) || stats.getMin() != 1 || expanded != 6)
            throw new AssertionError();
    }
}
