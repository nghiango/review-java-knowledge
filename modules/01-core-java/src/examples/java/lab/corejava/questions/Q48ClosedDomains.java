package lab.corejava.questions;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

public final class Q48ClosedDomains {
    private Q48ClosedDomains() {}

    public static void main(String[] args) {
        enumFixedInstances();
        sealedVariantPayloads();
        openExtensionPoint();
    }

    // Fixed set of named instances, same shape for every variant -> enum.
    private enum Status {
        NEW,
        PAID,
        REFUNDED
    }

    private static void enumFixedInstances() {
        var allowed = EnumSet.of(Status.NEW, Status.PAID);
        var labels = new EnumMap<Status, String>(Status.class);
        labels.put(Status.PAID, "settled");
        System.out.println(allowed.contains(Status.PAID)); // true
        System.out.println(labels.get(Status.PAID)); // "settled"
        System.out.println(Status.values().length); // 3: every instance enumerable
    }

    // Closed set of types, each carrying different state -> sealed + records.
    private sealed interface Result permits Accepted, Rejected {}

    private record Accepted(String id) implements Result {}

    private record Rejected(String reason) implements Result {}

    private static String describe(Result result) {
        return switch (result) {
            case Accepted(var id) -> id;
            case Rejected(var reason) -> reason;
        };
    }

    private static void sealedVariantPayloads() {
        List<Result> results = List.of(new Accepted("order-7"), new Rejected("limit"));
        for (Result r : results) {
            System.out.println(describe(r)); // "order-7", then "limit": exhaustive switch
        }
    }

    // Outside teams must add variants -> open interface, no exhaustiveness guarantees.
    private interface Notifier {
        void send(String message);
    }

    private static final class MailNotifier implements Notifier {
        @Override
        public void send(String message) {
            System.out.println("mail: " + message);
        }
    }

    private static void notifyAll(List<Notifier> notifiers, String message) {
        notifiers.forEach(n -> n.send(message)); // any implementor, known or future
    }

    private static void openExtensionPoint() {
        notifyAll(List.of(new MailNotifier(), message -> System.out.println("sms: " + message)), "hi");
        // "mail: hi" then "sms: hi": a lambda implementor the API never declared
    }
}
