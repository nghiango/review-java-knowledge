package lab.springtransactions.multidatasource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class InvoiceStore {

    private final JdbcTemplate jdbc;

    public InvoiceStore(@Qualifier("billingJdbc") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Without the qualifier, @Transactional would start a transaction on the orders database,
    // and these billing statements would run outside it, each autocommitted.
    @Transactional(transactionManager = "billingTransactionManager")
    public void issue(String orderId, int amountCents) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("Invoice amount must be positive");
        }
        jdbc.update(
                "insert into invoices(order_id, amount_cents) values (?, ?)", orderId, amountCents);
    }
}
