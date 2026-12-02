package lab.jpahibernate.batchfetch;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

@Entity
@Table(name = "catalog_stores")
public class Store {

    @Id @GeneratedValue private Long id;

    private String name;

    // Way 4: subselect. The first access loads this collection for EVERY store returned by the
    // query that loaded the stores, by repeating that query as a subselect.
    @OneToMany(mappedBy = "store")
    @Fetch(FetchMode.SUBSELECT)
    private List<Product> products = new ArrayList<>();

    protected Store() {}

    public Store(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public List<Product> getProducts() {
        return products;
    }
}
