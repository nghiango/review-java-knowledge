package lab.corejava.questions;

public final class Q54ClockAndTimeTypes {
    private Q54ClockAndTimeTypes() {}

    public static void main(String[] args) throws Exception {
        var instant = java.time.Instant.parse("2025-01-01T00:00:00Z");
        var clock = java.time.Clock.fixed(instant, java.time.ZoneOffset.UTC);
        var zone = java.time.ZoneId.of("America/New_York");
        var localDate = java.time.LocalDate.now(clock.withZone(zone)); // 2024-12-31
        var offset = instant.atOffset(java.time.ZoneOffset.ofHours(-5));
        System.out.println(localDate); // 2024-12-31
        if (!offset.toInstant().equals(instant) || localDate.getYear() != 2024)
            throw new AssertionError();
    }
}
