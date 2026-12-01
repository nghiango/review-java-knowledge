package lab.springtransactions.transactionalevents;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderPlacementService {
    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;

    public OrderPlacementService(JdbcTemplate jdbc, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.events = events;
    }

    // Case 1: SQL alone publishes nothing, so no listener runs.
    @Transactional
    public void insertOnly(String orderId) {
        insert(orderId);
    }

    // Case 2: the event is held by the transaction and released when it commits.
    @Transactional
    public void placeOrder(String orderId) {
        insert(orderId);
        events.publishEvent(new OrderPlacedEvent(orderId));
    }

    // Case 3: the event was published, but the transaction then rolls back.
    @Transactional
    public void placeOrderThenFail(String orderId) {
        insert(orderId);
        events.publishEvent(new OrderPlacedEvent(orderId));
        throw new IllegalStateException("Payment declined after the event was published");
    }

    // Case 4: one listener call per published event, all deferred to the same commit.
    @Transactional
    public void placeOrders(List<String> orderIds) {
        for (String orderId : orderIds) {
            insert(orderId);
            events.publishEvent(new OrderPlacedEvent(orderId));
        }
    }

    // Case 5: no transaction is active, so there is no commit to wait for.
    public void placeOrderWithoutTransaction(String orderId) {
        insert(orderId);
        events.publishEvent(new OrderPlacedEvent(orderId));
    }

    private void insert(String orderId) {
        jdbc.update("insert into event_orders(id) values (?)", orderId);
    }
}
