package lab.jpahibernate.batchfetch;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "catalog_products")
public class Product {

    @Id @GeneratedValue private Long id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY)
    private Supplier supplier;

    protected Product() {}

    public Product(String name, Category category, Store store, Supplier supplier) {
        this.name = name;
        this.category = category;
        this.store = store;
        this.supplier = supplier;
    }

    public String getName() {
        return name;
    }

    public Category getCategory() {
        return category;
    }

    public Store getStore() {
        return store;
    }

    public Supplier getSupplier() {
        return supplier;
    }
}
