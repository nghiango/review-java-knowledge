package lab.corejava.questions;

public final class Q62AtomicMapUpdates {
    private Q62AtomicMapUpdates() {}

    public static void main(String[] args) throws Exception {
        var counts = new java.util.concurrent.ConcurrentHashMap<String, Integer>();
        counts.merge("orders", 1, Integer::sum);
        counts.compute("orders", (key, value) -> value + 1);
        Integer old = counts.putIfAbsent("orders", 99); // 2
        System.out.println(counts.get("orders")); // 2
        counts.compute("orders", (key, value) -> null);
        System.out.println(counts.containsKey("orders")); // false
        if (old != 2 || counts.containsKey("orders")) throw new AssertionError();
    }
}
