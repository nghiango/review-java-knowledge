package lab.jpahibernate.nplusone;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderPageService {

    private final OrderRepository orders;

    public OrderPageService(OrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public Page<Order> pageWithItems(int page, int size) {
        // A unique sort key keeps pages stable: no order appears on two pages or on none.
        Page<Long> ids = orders.findOrderIds(PageRequest.of(page, size, Sort.by("id")));
        Map<Long, Order> byId =
                orders.findWithItemsByIdIn(ids.getContent()).stream()
                        .collect(Collectors.toMap(Order::getId, Function.identity()));
        // The IN query returns rows in any order, so restore the page order from step 1.
        return ids.map(byId::get);
    }
}
