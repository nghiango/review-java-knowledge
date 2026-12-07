package lab.corejava.questions;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class Q42DstScheduling {
    private Q42DstScheduling() {}

    public static void main(String[] args) {
        ZoneId zone = ZoneId.of("Europe/Paris");
        LocalDateTime missing = LocalDateTime.of(2025, 3, 30, 2, 30);
        int validOffsets = zone.getRules().getValidOffsets(missing).size(); // 0
        ZonedDateTime start = ZonedDateTime.of(2025, 3, 29, 12, 0, 0, 0, zone);
        long calendarHours = Duration.between(start, start.plus(Period.ofDays(1))).toHours(); // 23
        int elapsedHour = start.plus(Duration.ofDays(1)).getHour(); // 13
        System.out.println(calendarHours); // 23
        if (validOffsets != 0 || calendarHours != 23 || elapsedHour != 13) {
            throw new AssertionError();
        }
    }
}
