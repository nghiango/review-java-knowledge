package lab.corejava.questions;

public final class Q67InitializationFailure {
    private Q67InitializationFailure() {}

    public static void main(String[] args) throws Exception {
        boolean initialFailure = false;
        try {
            Class.forName(Failing.class.getName(), true, Failing.class.getClassLoader());
        } catch (ExceptionInInitializerError expected) {
            initialFailure = true;
        }
        boolean laterFailure = false;
        try {
            Class.forName(Failing.class.getName(), true, Failing.class.getClassLoader());
        } catch (NoClassDefFoundError expected) {
            laterFailure = true;
        }
        System.out.println(initialFailure + ":" + laterFailure); // "true:true"
        if (!initialFailure || !laterFailure) throw new AssertionError();
    }

    private static final class Failing {
        static {
            initialize();
        }

        private static void initialize() {
            throw new IllegalStateException("invalid startup configuration");
        }
    }
}
