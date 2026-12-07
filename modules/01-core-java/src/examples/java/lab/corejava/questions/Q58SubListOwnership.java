package lab.corejava.questions;

public final class Q58SubListOwnership {
    private Q58SubListOwnership() {}

    public static void main(String[] args) throws Exception {
        var all = new java.util.ArrayList<>(java.util.List.of("a", "b", "c"));
        var view = all.subList(1, 3);
        var snapshot = java.util.List.copyOf(view);
        view.set(0, "changed");
        System.out.println(all); // [a, changed, c]
        view.clear();
        System.out.println(all); // [a]
        if (!snapshot.equals(java.util.List.of("b", "c")) || all.size() != 1)
            throw new AssertionError();
    }
}
