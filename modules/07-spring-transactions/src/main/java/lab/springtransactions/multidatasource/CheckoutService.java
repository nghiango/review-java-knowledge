package lab.springtransactions.multidatasource;

import org.springframework.stereotype.Service;

/**
 * Not @Transactional: there is no single transaction that spans two databases. Each store commits
 * on its own, and a failure in the second step is repaired by a compensating action in the first
 * database. A crash between the steps still needs recovery, for example an outbox record plus a
 * retrying relay (see distributed data patterns).
 */
@Service
public class CheckoutService {

    private final OrderStore orders;
    private final InvoiceStore invoices;

    public CheckoutService(OrderStore orders, InvoiceStore invoices) {
        this.orders = orders;
        this.invoices = invoices;
    }

    public void checkout(String orderId, int amountCents) {
        orders.place(orderId); // commit 1: orders database
        try {
            invoices.issue(orderId, amountCents); // commit 2: billing database
        } catch (RuntimeException billingFailed) {
            orders.cancel(orderId); // compensate: commit 1 cannot be rolled back anymore
            throw billingFailed;
        }
    }
}
