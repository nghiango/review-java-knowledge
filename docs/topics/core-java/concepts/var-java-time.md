## `var` and `java.time`

### `var` — local type inference

`var` lets the compiler infer the declared type from the initializer. The variable still has a
**static type** — inference happens at compile time and is erased from bytecode; this is not
dynamic typing.

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/examples/LanguageSemanticsDemo.java:8:17"
```

| Legal | Illegal |
|---|---|
| `var list = List.of(...)` | `var x;` — no initializer |
| `for (var s : list)` | `var x = null;` — no target type |
| `try (var in = open())` | Fields, method parameters, return types |
| `var n = 42;` | `var` as a type name elsewhere (`var` is not a reserved word — it stays valid as a class name) |

Readability trade-off — `var` is best when the type is *obvious or irrelevant* (`var path = Path.of(...)`),
worst when it *hides* the type (`var result = service.compute();` — what is `result`?). In reviews,
a `var` that makes you open an IDE hover to learn the type has failed its purpose. Diamond
interactions matter too: `var list = new ArrayList<>()` infers `ArrayList<Object>`.

### `java.time` (JSR-310)

The modern date/time API replaced `java.util.Date`/`Calendar`/`SimpleDateFormat` — which were
mutable, non-thread-safe, 0-indexed-month traps — with immutable, fluent, thread-safe types:

| Type | Represents | Use when |
|---|---|---|
| `LocalDate` / `LocalTime` / `LocalDateTime` | Date/time with **no zone** — a wall-clock reading | Birthdays, business dates, "9am in user's city" |
| `ZonedDateTime` | Instant + zone rules (DST-aware) | Displaying/scheduling in a real timezone |
| `Instant` | A point on the UTC timeline (nanos since epoch) | Timestamps, log events, machine time |
| `OffsetDateTime` | Instant + fixed offset | API payloads where the zone is just `+02:00` |
| `Duration` | Amount of time (hours/min/sec/nanos) | Timeouts, elapsed measurement |
| `Period` | Date-based amount (years/months/days) | Calendar arithmetic ("3 months later") |
| `DateTimeFormatter` | Thread-safe parser/printer | Replace `SimpleDateFormat` everywhere |

Senior traps:

- `LocalDateTime.now()` is zone-*agnostic*, not UTC — it reads the host's default zone. Passing
  `LocalDateTime` across services in different zones silently shifts meaning; use `Instant` for
  storage/wire, convert to `ZonedDateTime` only at the boundary.
- `Duration` vs `Period`: `Duration.between` on two `LocalDate`s fails — it's temporal-unit based;
  use `Period.between` for calendar gaps and `Duration` for clock gaps.
- `DateTimeFormatter` is immutable and thread-safe — unlike `SimpleDateFormat`, it can be a
  `static final` constant.
