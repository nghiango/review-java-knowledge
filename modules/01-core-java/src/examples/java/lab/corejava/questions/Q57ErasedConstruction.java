package lab.corejava.questions;

public final class Q57ErasedConstruction {
    private Q57ErasedConstruction() {}

    public static void main(String[] args) throws Exception {
        var factory = new Factory<java.util.ArrayList<String>>(java.util.ArrayList::new);
        var first = factory.create();
        first.add("order");
        var second = factory.create();
        boolean sameRuntimeClass =
                first.getClass() == new java.util.ArrayList<Integer>().getClass(); // true
        System.out.println(second.isEmpty()); // true
        if (!sameRuntimeClass || !second.isEmpty() || first == second) throw new AssertionError();
    }

    private record Factory<T>(java.util.function.Supplier<T> supplier) {
        T create() {
            return supplier.get();
        }
    }
}
