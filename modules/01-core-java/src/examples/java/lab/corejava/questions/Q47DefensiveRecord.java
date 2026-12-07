package lab.corejava.questions;

public final class Q47DefensiveRecord {
    private Q47DefensiveRecord() {}

    public static void main(String[] args) throws Exception {
        byte[] input = {1, 2};
        var value = new Payload(input);
        input[0] = 9;
        value.bytes()[0] = 8;
        System.out.println(value.bytes()[0]); // 1
        if (value.bytes()[0] != 1) throw new AssertionError();
        boolean rejected = false;
        try {
            new Payload(new byte[0]);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError();
    }

    private record Payload(byte[] bytes) {
        Payload {
            if (bytes.length == 0) throw new IllegalArgumentException("empty payload");
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }
}
