package lab.corejava.questions;

public final class Q33StaticDispatch {
    private Q33StaticDispatch() {}

    public static void main(String[] args) {
        Parent value = new Child();
        System.out.println(Parent.kind()); // "parent"
        System.out.println(Child.kind()); // "child"
        System.out.println(value.name()); // "child"
        if (!value.name().equals("child")) throw new AssertionError();
    }

    static class Parent {
        static String kind() {
            return "parent";
        }

        String name() {
            return "parent";
        }
    }

    static final class Child extends Parent {
        static String kind() {
            return "child";
        }

        @Override
        String name() {
            return "child";
        }
    }
}
