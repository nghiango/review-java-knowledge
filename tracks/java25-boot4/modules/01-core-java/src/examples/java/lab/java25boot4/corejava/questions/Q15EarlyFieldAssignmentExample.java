package lab.java25boot4.corejava.questions;

public class Q15EarlyFieldAssignmentExample {

    abstract static class Endpoint {
        final String description;

        Endpoint() {
            this.description = describe(); // calls an overridable method
        }

        abstract String describe();
    }

    static class LateInit extends Endpoint {
        private final int port;

        LateInit(int port) {
            super();
            this.port = port; // assigned after Endpoint() already called describe()
        }

        @Override
        String describe() {
            return "port=" + port;
        }
    }

    static class EarlyInit extends Endpoint {
        private final int port;

        EarlyInit(int port) {
            this.port = port; // allowed in the prologue: assign, never read
            super();
        }

        @Override
        String describe() {
            return "port=" + port;
        }
    }

    public static void main(String[] args) {
        System.out.println(new LateInit(8080).description); // "port=0"
        System.out.println(new EarlyInit(8080).description); // "port=8080"
    }
}
