package lab.corejava.questions;

public final class Q52BufferAtomicity {
    private Q52BufferAtomicity() {}

    public static void main(String[] args) throws Exception {
        var buffer = new StringBuffer("order");
        String taken = take(buffer); // "order"
        System.out.println(buffer.length()); // 0
        if (!taken.equals("order") || buffer.length() != 0) throw new AssertionError();
    }

    private static String take(StringBuffer buffer) {
        synchronized (buffer) {
            String value = buffer.toString();
            buffer.setLength(0);
            return value;
        }
    }
}
