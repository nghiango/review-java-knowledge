package lab.jpahibernate.nplusone;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // Fetch plan declared on the repository method: load items together with the orders.
    @EntityGraph(attributePaths = "items")
    List<Order> findByCustomerName(String customerName);

    // Pagination step 1: page parent IDs only, so LIMIT/OFFSET counts orders, not joined rows.
    @Query(value = "select o.id from Order o", countQuery = "select count(o) from Order o")
    Page<Long> findOrderIds(Pageable pageable);

    // Pagination step 2: fetch the details for exactly those IDs in one query.
    @Query("select o from Order o left join fetch o.items where o.id in :ids")
    List<Order> findWithItemsByIdIn(Collection<Long> ids);
}
