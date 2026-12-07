package lab.corejava.questions;

public final class Q44OpenClosedPolicy {
    private Q44OpenClosedPolicy() {}

    public static void main(String[] args) throws Exception {
        var policy = new Pricing(amount -> amount / 10);
        int total = policy.total(100); // 90 minor units
        System.out.println(total); // 90
        if (total != 90) throw new AssertionError();
    }

    private record Pricing(java.util.function.IntUnaryOperator discount) {
        int total(int amount) {
            return amount - discount.applyAsInt(amount);
        }
    }
}
