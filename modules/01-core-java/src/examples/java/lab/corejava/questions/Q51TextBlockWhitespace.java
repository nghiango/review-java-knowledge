package lab.corejava.questions;

public final class Q51TextBlockWhitespace {
    private Q51TextBlockWhitespace() {}

    public static void main(String[] args) throws Exception {
        String query =
                """
                SELECT id
                FROM orders
                WHERE customer_id = ?
                """;
        boolean expected = query.equals("SELECT id\nFROM orders\nWHERE customer_id = ?\n"); // true
        System.out.println(expected); // true
        if (!expected) throw new AssertionError();
    }
}
