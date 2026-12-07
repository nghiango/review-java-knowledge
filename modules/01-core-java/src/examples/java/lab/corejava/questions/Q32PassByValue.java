package lab.corejava.questions;

public final class Q32PassByValue {
    private Q32PassByValue() {}

    public static void main(String[] args) {
        StringBuilder value = new StringBuilder("order");
        mutate(value);
        System.out.println(value.toString()); // "order-updated"
        if (!value.toString().equals("order-updated")) throw new AssertionError(value);
    }

    private static void mutate(StringBuilder value) {
        value.append("-updated");
        value = new StringBuilder("replacement");
    }
}
