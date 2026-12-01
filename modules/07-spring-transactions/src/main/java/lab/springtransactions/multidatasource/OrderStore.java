package lab.springtransactions.multidatasource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class OrderStore {

    private final JdbcTemplate jdbc;

    public OrderStore(@Qualifier("ordersJdbc") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Naming the manager explicitly documents which database this transaction covers.
    @Transactional(transactionManager = "ordersTransactionManager")
    public void place(String orderId) {
        jdbc.update("insert into orders(id, status) values (?, 'PLACED')", orderId);
    }

    @Transactional(transactionManager = "ordersTransactionManager")
    public void cancel(String orderId) {
        jdbc.update("update orders set status = 'CANCELLED' where id = ?", orderId);
    }
}
