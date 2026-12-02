package lab.jpahibernate.batchfetch;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ordinary lazy-traversal service code: load parents with findAll(), then walk an association.
 * Without batching each method would be N+1; the mappings decide how many queries actually run.
 */
@Service
@Transactional(readOnly = true)
public class CatalogReportService {

    private final CategoryRepository categories;
    private final StoreRepository stores;
    private final ProductRepository products;

    public CatalogReportService(
            CategoryRepository categories, StoreRepository stores, ProductRepository products) {
        this.categories = categories;
        this.stores = stores;
        this.products = products;
    }

    // Category.products has @BatchSize(size = 5).
    public Map<String, Integer> productCountByCategory() {
        Map<String, Integer> counts = new TreeMap<>();
        for (Category category : categories.findAll()) {
            counts.put(category.getName(), category.getProducts().size());
        }
        return counts;
    }

    // Store.products has @Fetch(FetchMode.SUBSELECT).
    public Map<String, Integer> productCountByStore() {
        Map<String, Integer> counts = new TreeMap<>();
        for (Store store : stores.findAll()) {
            counts.put(store.getName(), store.getProducts().size());
        }
        return counts;
    }

    // Product.supplier is a lazy proxy, and the Supplier class has @BatchSize(size = 5).
    public List<String> supplierNames() {
        return products.findAll().stream()
                .map(product -> product.getSupplier().getName())
                .distinct()
                .sorted()
                .toList();
    }
}
