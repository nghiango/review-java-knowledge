package lab.jpahibernate.nplusone;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Walks every order's lazy items collection. Without batch fetching this issues one query per order
 * (N+1); with {@code hibernate.default_batch_fetch_size} the same code initializes several
 * collections per query.
 */
@Service
public class LazyItemReport {

    private final OrderRepository orders;

    public LazyItemReport(OrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public int countItemsByWalkingLazyCollections() {
        int items = 0;
        for (Order order : orders.findAll()) {
            items += order.getItems().size();
        }
        return items;
    }
}
