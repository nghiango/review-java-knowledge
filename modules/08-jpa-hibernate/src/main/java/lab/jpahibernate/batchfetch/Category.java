package lab.jpahibernate.batchfetch;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "catalog_categories")
public class Category {

    @Id @GeneratedValue private Long id;

    private String name;

    // Way 2: batch size on one collection. The first access initializes this collection for up to
    // 5 categories already loaded in the persistence context, in one query.
    @OneToMany(mappedBy = "category")
    @BatchSize(size = 5)
    private List<Product> products = new ArrayList<>();

    protected Category() {}

    public Category(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public List<Product> getProducts() {
        return products;
    }
}
