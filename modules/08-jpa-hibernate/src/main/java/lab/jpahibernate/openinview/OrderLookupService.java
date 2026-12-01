package lab.jpahibernate.openinview;

import java.util.List;
import lab.jpahibernate.nplusone.Order;
import lab.jpahibernate.nplusone.OrderItem;
import lab.jpahibernate.nplusone.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderLookupService {

    private final OrderRepository orders;

    public OrderLookupService(OrderRepository orders) {
        this.orders = orders;
    }

    // Returns a managed entity whose items are still lazy: the caller decides when SQL runs.
    @Transactional
    public Order findOrder(Long id) {
        return orders.findById(id).orElseThrow();
    }

    // readOnly affects this transaction only. With open-in-view the entity stays managed afterward,
    // so a later write transaction in the same request still flushes changes made to it.
    @Transactional(readOnly = true)
    public Order findOrderReadOnly(Long id) {
        return orders.findById(id).orElseThrow();
    }

    // An unrelated write transaction later in the same request.
    @Transactional
    public long countOrders() {
        return orders.count();
    }

    // The fix: load what the response needs inside the transaction and return a DTO.
    @Transactional(readOnly = true)
    public OrderView findOrderView(Long id) {
        Order order = orders.findById(id).orElseThrow();
        List<String> products = order.getItems().stream().map(OrderItem::getProductName).toList();
        return new OrderView(order.getId(), order.getCustomerName(), products);
    }

    public record OrderView(Long id, String customerName, List<String> products) {}
}
