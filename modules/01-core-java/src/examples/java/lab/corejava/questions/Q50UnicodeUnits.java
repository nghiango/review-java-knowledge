package lab.corejava.questions;

public final class Q50UnicodeUnits {
    private Q50UnicodeUnits() {}

    public static void main(String[] args) throws Exception {
        String text = "A\uD83D\uDE00";
        int units = text.length(); // 3 UTF-16 code units
        int points = text.codePointCount(0, text.length()); // 2 code points
        int bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length; // 5
        System.out.println(units + ":" + points + ":" + bytes); // "3:2:5"
        if (units != 3 || points != 2 || bytes != 5) throw new AssertionError();
    }
}
