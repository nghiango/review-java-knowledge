package lab.corejava.questions;

public final class Q34VarInference {
    private Q34VarInference() {}

    public static void main(String[] args) {
        var values = new java.util.ArrayList<>();
        values.add("order");
        values.add(42);
        System.out.println(values); // [order, 42]
        var names = new java.util.ArrayList<String>();
        names.add("order");
        if (values.size() != 2 || names.size() != 1) throw new AssertionError();
    }
}
