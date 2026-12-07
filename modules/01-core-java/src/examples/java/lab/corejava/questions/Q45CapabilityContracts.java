package lab.corejava.questions;

public final class Q45CapabilityContracts {
    private Q45CapabilityContracts() {}

    public static void main(String[] args) throws Exception {
        Readable archive = () -> "archived-order";
        String value = export(archive); // "archived-order"
        System.out.println(value); // "archived-order"
        if (!value.equals("archived-order")) throw new AssertionError();
    }

    private interface Readable {
        String read();
    }

    private interface Writable {
        void write(String value);
    }

    private static String export(Readable source) {
        return source.read();
    }
}
