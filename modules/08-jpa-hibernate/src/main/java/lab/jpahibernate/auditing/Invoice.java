package lab.jpahibernate.auditing;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Audited only by extending Auditable: no listener or audit fields here.
@Entity
@Table(name = "audited_invoices")
public class Invoice extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int amountCents;

    protected Invoice() {}

    public Invoice(int amountCents) {
        this.amountCents = amountCents;
    }

    public void adjust(int amountCents) {
        this.amountCents = amountCents;
    }

    public Long getId() {
        return id;
    }

    public int getAmountCents() {
        return amountCents;
    }
}
