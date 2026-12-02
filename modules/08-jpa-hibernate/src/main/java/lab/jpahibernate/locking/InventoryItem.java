package lab.jpahibernate.locking;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sku;

    private int stock;

    // Hibernate adds "where version = ?" to every update and increments it on success.
    @Version private long version;

    protected InventoryItem() {}

    public InventoryItem(String sku, int stock) {
        this.sku = sku;
        this.stock = stock;
    }

    public void reserve(int quantity) {
        if (quantity > stock) {
            throw new InsufficientStockException(sku, stock, quantity);
        }
        stock -= quantity;
    }

    public void restockTo(int newStock) {
        if (newStock < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        stock = newStock;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public int getStock() {
        return stock;
    }

    public long getVersion() {
        return version;
    }
}
