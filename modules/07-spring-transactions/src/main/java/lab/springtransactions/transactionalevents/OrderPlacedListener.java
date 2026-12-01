package lab.springtransactions.transactionalevents;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// Records each call instead of sending email so the tests can assert exactly what ran and when.
@Component
public class OrderPlacedListener {
    private final JdbcTemplate jdbc;
    private final List<String> calls = new CopyOnWriteArrayList<>();

    public OrderPlacedListener(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void beforeCommit(OrderPlacedEvent event) {
        calls.add("BEFORE_COMMIT " + event.orderId());
    }

    // AFTER_COMMIT is the default phase.
    @TransactionalEventListener
    public void afterCommit(OrderPlacedEvent event) {
        calls.add("AFTER_COMMIT " + event.orderId() + " saved=" + saved(event.orderId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(OrderPlacedEvent event) {
        calls.add("AFTER_ROLLBACK " + event.orderId() + " saved=" + saved(event.orderId()));
    }

    // Also AFTER_COMMIT, but runs immediately when the event is published outside a transaction.
    @TransactionalEventListener(fallbackExecution = true)
    public void afterCommitOrWithoutTransaction(OrderPlacedEvent event) {
        calls.add("FALLBACK " + event.orderId());
    }

    public List<String> calls() {
        return List.copyOf(calls);
    }

    public void clear() {
        calls.clear();
    }

    private boolean saved(String orderId) {
        Integer rows =
                jdbc.queryForObject(
                        "select count(*) from event_orders where id = ?", Integer.class, orderId);
        return rows != null && rows > 0;
    }
}
