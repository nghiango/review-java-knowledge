package lab.jpahibernate.batchfetch;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

// Way 3: batch size on the entity class. Initializing one lazy Supplier proxy also initializes up
// to 4 other uninitialized Supplier proxies in the persistence context, in one query.
@Entity
@Table(name = "catalog_suppliers")
@BatchSize(size = 5)
public class Supplier {

    @Id @GeneratedValue private Long id;

    private String name;

    protected Supplier() {}

    public Supplier(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
