package lab.corejava.questions;

public final class Q71PerItemFailures {
    private Q71PerItemFailures() {}

    public static void main(String[] args) throws Exception {
        var results =
                java.util.List.of("12", "bad", "7").stream()
                        .map(Q71PerItemFailures::parse)
                        .toList();
        long rejected = results.stream().filter(result -> result.error() != null).count(); // 1
        System.out.println(rejected); // 1
        if (results.size() != 3 || rejected != 1 || results.getFirst().value() != 12)
            throw new AssertionError();
    }

    private record Parsed(Integer value, String error) {}

    private static Parsed parse(String input) {
        try {
            return new Parsed(Integer.valueOf(input), null);
        } catch (NumberFormatException expected) {
            return new Parsed(null, "invalid integer");
        }
    }
}
