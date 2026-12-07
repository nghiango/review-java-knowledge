package lab.corejava.questions;

public final class Q46EqualityDispatch {
    private Q46EqualityDispatch() {}

    public static void main(String[] args) throws Exception {
        Object first = new CustomerId(7);
        Object equal = new CustomerId(7);
        Object otherType = new InvoiceId(7);
        System.out.println(first.equals(equal)); // true through Object references
        System.out.println(first.equals(otherType)); // false
        if (!first.equals(equal) || first.equals(otherType) || otherType.equals(first)) {
            throw new AssertionError();
        }
    }

    private record CustomerId(long id) {}

    private record InvoiceId(long id) {}
}
