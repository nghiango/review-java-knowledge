package lab.corejava.questions;

public final class Q53InitializationAndNesting {
    private Q53InitializationAndNesting() {}

    public static void main(String[] args) throws Exception {
        int constant = Holder.CONSTANT; // 7, does not initialize Holder
        boolean before = initialized; // false
        int value = Holder.VALUE; // 12, initializes Holder once
        var nested = new Holder.Nested();
        System.out.println(before + ":" + value); // "false:12"
        if (constant != 7 || before || !initialized || nested.value() != 12)
            throw new AssertionError();
    }

    private static boolean initialized;

    private static final class Holder {
        static final int CONSTANT = 7;
        static final int VALUE = initialize();

        static {
            initialized = true;
        }

        private static int initialize() {
            return 12;
        }

        static final class Nested {
            int value() {
                return VALUE;
            }
        }
    }
}
