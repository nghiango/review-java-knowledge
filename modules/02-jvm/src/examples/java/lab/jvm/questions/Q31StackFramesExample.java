package lab.jvm.questions;

public final class Q31StackFramesExample {
    private Q31StackFramesExample() {}

    static int invoiceTotal(int unitPrice, int quantity, int delivery) {
        int subtotal = unitPrice * quantity;
        return subtotal + delivery;
    }

    static int boundedDepth(int remaining) {
        if (remaining == 0) {
            return 0;
        }
        return 1 + boundedDepth(remaining - 1);
    }

    public static void main(String[] args) {
        int total = invoiceTotal(12, 3, 5); // 41; inspect iload/imul/istore/iadd with javap
        int depth = boundedDepth(20); // 20; deliberately bounded, not a stack-exhaustion test
        if (total != 41 || depth != 20) {
            throw new AssertionError("unexpected invoice or depth");
        }
        System.out.println(total + ":" + depth); // 41:20
    }
}
