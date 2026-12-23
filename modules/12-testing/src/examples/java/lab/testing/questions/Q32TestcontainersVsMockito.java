package lab.testing.questions;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import lab.testing.pricing.Money;
import lab.testing.pricing.PaymentGateway;

/**
 * Q32: When a Mockito mock is enough and when only Testcontainers can observe the defect.
 *
 * <p>A mock is the right double when the assertion is about the <em>collaboration</em> through a
 * port — that {@code charge} was invoked once, with this amount. A mock answers the test's own
 * assumption, so it can never be evidence about the engine behind the port. The moment the defect
 * lives in infrastructure semantics — SQL dialect, a unique index, transaction isolation,
 * serializer round-trips, broker acknowledgement — the assertion needs the real engine, and
 * Testcontainers supplies it without changing production wiring. The fake below shows the trap from
 * the middle: a hand-written store that is "close enough" yet silently allows what PostgreSQL's
 * unique index forbids.
 */
public class Q32TestcontainersVsMockito {

    /** Port under test: the boundary between service code and the store. */
    interface CustomerStore {

        Optional<Money> balanceOf(String email);

        void save(String email, Money balance);
    }

    /**
     * A hand-written fake: real behaviour, but only the behaviour the author wrote. The map is
     * case-sensitive where a PostgreSQL {@code citext} column is not, enforces no unique
     * constraint, and knows nothing of serialisation or transaction visibility.
     */
    static final class MapBackedStore implements CustomerStore {

        private final Map<String, Money> rows = new HashMap<>();

        @Override
        public Optional<Money> balanceOf(String email) {
            return Optional.ofNullable(rows.get(email));
        }

        @Override
        public void save(String email, Money balance) {
            rows.put(email, balance); // a real unique index would reject the second save — silently
        }
    }

    /** A service whose only interesting question is whether it calls the port correctly. */
    static class BillingService {

        private final PaymentGateway gateway;
        private final CustomerStore store;

        BillingService(PaymentGateway gateway, CustomerStore store) {
            this.gateway = gateway;
            this.store = store;
        }

        void chargeAndRecord(String email, Money amount) {
            gateway.charge(amount);
            store.save(email, amount);
        }
    }

    public static void main(String[] args) {
        // Mockito answers the collaboration question: did the service call the port once, with the
        // right argument? No engine is needed, and none should be paid for.
        PaymentGateway gateway = mock(PaymentGateway.class);
        CustomerStore store = mock(CustomerStore.class);
        new BillingService(gateway, store).chargeAndRecord("ada@lab.dev", new Money(3798));
        verify(gateway).charge(new Money(3798)); // the port's contract, observed
        verify(store).save("ada@lab.dev", new Money(3798));

        // A stubbed read also fine — the question is still about the service's logic.
        when(store.balanceOf("ada@lab.dev")).thenReturn(Optional.of(new Money(100)));
        Money seen = store.balanceOf("ada@lab.dev").orElseThrow(); // 100

        // What the MapBackedStore cannot observe — each needs the real engine via Testcontainers:
        MapBackedStore fake = new MapBackedStore();
        fake.save("Ada@lab.dev", new Money(1));
        fake.save("ada@lab.dev", new Money(2)); // two rows; a unique index would have rejected one
        int fakeRows = fake.rows.size(); // 2 — the fake silently permits the duplicate
        boolean caseInsensitiveLookup = fake.balanceOf("ADA@LAB.DEV").isPresent(); // false
        //
        // Only the real PostgreSQL container can answer:
        //   * does the UNIQUE index reject the second save? (constraint semantics)
        //   * does a citext / ILIKE lookup match case-insensitively? (collation)
        //   * does SELECT ... FOR UPDATE SKIP LOCKED hand rows to two workers once? (locking)
        //   * does the JSONB payload round-trip through ->> operators? (SQL dialect)
        //   * does another transaction see the row before commit? (isolation)
        // And only a real broker container answers offset/commit, redelivery and ack semantics.

        System.out.println("Stubbed balance: " + seen); // 100
        System.out.println("Fake rows after duplicate save: " + fakeRows); // 2
        System.out.println("Fake case-insensitive hit: " + caseInsensitiveLookup); // false
    }
}
