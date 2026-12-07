package lab.corejava.questions;

public final class Q48ClosedDomains {
    private Q48ClosedDomains() {}

    public static void main(String[] args) throws Exception {
        var allowed = java.util.EnumSet.of(Status.NEW, Status.PAID);
        var labels = new java.util.EnumMap<Status, String>(Status.class);
        labels.put(Status.PAID, "settled");
        String result = describe(new Accepted("order-7")); // "order-7"
        System.out.println(allowed.contains(Status.PAID)); // true
        if (!result.equals("order-7") || !labels.get(Status.PAID).equals("settled")) {
            throw new AssertionError();
        }
    }

    private enum Status {
        NEW,
        PAID
    }

    private sealed interface Result permits Accepted, Rejected {}

    private record Accepted(String id) implements Result {}

    private record Rejected(String reason) implements Result {}

    private static String describe(Result result) {
        return switch (result) {
            case Accepted(var id) -> id;
            case Rejected(var reason) -> reason;
        };
    }
}
