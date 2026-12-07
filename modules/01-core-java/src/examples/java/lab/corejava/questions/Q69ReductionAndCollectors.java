package lab.corejava.questions;

public final class Q69ReductionAndCollectors {
    private Q69ReductionAndCollectors() {}

    public static void main(String[] args) throws Exception {
        var values = java.util.List.of(1, 2, 3, 4);
        int sum = values.parallelStream().reduce(0, Integer::sum); // 10
        var groups =
                values.stream()
                        .collect(
                                java.util.stream.Collectors.groupingBy(
                                        n -> n % 2,
                                        java.util.stream.Collectors.summingInt(Integer::intValue)));
        var totals =
                values.stream()
                        .collect(
                                java.util.stream.Collectors.teeing(
                                        java.util.stream.Collectors.counting(),
                                        java.util.stream.Collectors.summingInt(Integer::intValue),
                                        Totals::new));
        System.out.println(totals); // Totals[count=4, sum=10]
        if (sum != 10 || groups.get(0) != 6 || !totals.equals(new Totals(4, 10)))
            throw new AssertionError();
    }

    private record Totals(long count, int sum) {}
}
