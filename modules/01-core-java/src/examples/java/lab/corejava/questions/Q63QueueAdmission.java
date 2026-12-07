package lab.corejava.questions;

public final class Q63QueueAdmission {
    private Q63QueueAdmission() {}

    public static void main(String[] args) throws Exception {
        var queue = new java.util.concurrent.ArrayBlockingQueue<String>(1);
        boolean first = queue.offer("order-1"); // true
        boolean second = queue.offer("order-2"); // false, caller must handle overload
        String accepted = queue.poll(); // "order-1"
        System.out.println(first + ":" + second); // "true:false"
        if (!first || second || !"order-1".equals(accepted)) throw new AssertionError();
    }
}
