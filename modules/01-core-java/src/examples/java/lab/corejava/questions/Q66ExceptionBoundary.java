package lab.corejava.questions;

public final class Q66ExceptionBoundary {
    private Q66ExceptionBoundary() {}

    public static void main(String[] args) throws Exception {
        var cause = new java.io.IOException("internal storage detail");
        var translated = new LookupFailure("lookup failed", cause);
        String publicMessage = "Lookup temporarily unavailable";
        System.out.println(translated.getCause() == cause); // true
        if (translated.getCause() != cause || publicMessage.contains("storage"))
            throw new AssertionError();
    }

    private static final class LookupFailure extends RuntimeException {
        LookupFailure(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
