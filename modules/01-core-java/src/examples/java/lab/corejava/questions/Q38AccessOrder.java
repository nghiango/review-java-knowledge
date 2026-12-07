package lab.corejava.questions;

public final class Q38AccessOrder {
    private Q38AccessOrder() {}

    public static void main(String[] args) {
        var cache = new java.util.LinkedHashMap<String, Integer>(16, 0.75f, true);
        cache.put("a", 1);
        cache.put("b", 2);
        cache.get("a");
        System.out.println(cache.keySet()); // [b, a]
        if (!cache.firstEntry().getKey().equals("b")) throw new AssertionError();
    }
}
