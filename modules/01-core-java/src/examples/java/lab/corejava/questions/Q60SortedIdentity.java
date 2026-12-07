package lab.corejava.questions;

public final class Q60SortedIdentity {
    private Q60SortedIdentity() {}

    public static void main(String[] args) throws Exception {
        var a = new java.math.BigDecimal("1.0");
        var b = new java.math.BigDecimal("1.00");
        var hashed = new java.util.HashSet<>(java.util.List.of(a, b));
        var sorted = new java.util.TreeSet<>(java.util.List.of(a, b));
        System.out.println(hashed.size() + ":" + sorted.size()); // "2:1"
        var ranges = new java.util.TreeMap<Integer, String>();
        ranges.put(10, "low");
        ranges.put(20, "high");
        System.out.println(ranges.floorKey(15)); // 10
        if (hashed.size() != 2 || sorted.size() != 1 || ranges.ceilingKey(15) != 20)
            throw new AssertionError();
    }
}
