package lab.corejava.questions;

public final class Q37WildcardCapture {
    private Q37WildcardCapture() {}

    public static void main(String[] args) {
        java.util.List<String> names = new java.util.ArrayList<>(java.util.List.of("order"));
        java.util.List<?> unknown = names;
        Object first = unknown.getFirst(); // "order"
        unknown.clear();
        System.out.println(names.size()); // 0
        if (!first.equals("order") || !names.isEmpty()) throw new AssertionError();
    }
}
