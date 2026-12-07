package lab.corejava.questions;

public final class Q61IteratorContracts {
    private Q61IteratorContracts() {}

    public static void main(String[] args) throws Exception {
        var listeners = new java.util.concurrent.CopyOnWriteArrayList<>(java.util.List.of("a"));
        var snapshot = listeners.iterator();
        listeners.add("b");
        var seen = new java.util.ArrayList<String>();
        snapshot.forEachRemaining(seen::add);
        System.out.println(seen); // [a]
        var map = new java.util.concurrent.ConcurrentHashMap<String, Integer>();
        map.put("a", 1);
        var iterator = map.entrySet().iterator();
        map.put("b", 2);
        iterator.forEachRemaining(
                entry -> {
                    if (entry.getValue() == null) throw new AssertionError();
                });
        if (!seen.equals(java.util.List.of("a")) || listeners.size() != 2)
            throw new AssertionError();
    }
}
