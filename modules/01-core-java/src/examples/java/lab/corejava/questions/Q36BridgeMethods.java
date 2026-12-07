package lab.corejava.questions;

public final class Q36BridgeMethods {
    private Q36BridgeMethods() {}

    public static void main(String[] args) {
        Parent<String> value = new Child();
        System.out.println(value.get()); // "product"
        long bridges =
                java.util.Arrays.stream(Child.class.getDeclaredMethods())
                        .filter(java.lang.reflect.Method::isBridge)
                        .count();
        System.out.println(bridges); // 1
        if (bridges != 1 || !value.get().equals("product")) throw new AssertionError();
    }

    static class Parent<T> {
        T get() {
            return null;
        }
    }

    static final class Child extends Parent<String> {
        @Override
        String get() {
            return "product";
        }
    }
}
