package lab.jpahibernate.locking;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The same three strategies as InventoryService, written with a Spring Data repository. */
@Service
public class SpringDataInventoryService {

    private final InventoryItemRepository items;

    public SpringDataInventoryService(InventoryItemRepository items) {
        this.items = items;
    }

    // Optimistic: load, change, and let dirty checking write "where version = ?" at commit.
    // No save() call is needed for a managed entity.
    @Transactional
    public void reserveOptimistic(Long id, int quantity) {
        items.findById(id).orElseThrow().reserve(quantity);
    }

    // Optimistic with the version the client saw (e.g. from an ETag / If-Match header). JPA only
    // compares against the version it loaded, so a stale client version must be checked by hand.
    @Transactional
    public long restock(Long id, long expectedVersion, int newStock) {
        InventoryItem item = items.findById(id).orElseThrow();
        if (item.getVersion() != expectedVersion) {
            throw new ObjectOptimisticLockingFailureException(InventoryItem.class, id);
        }
        item.restockTo(newStock);
        items.flush(); // run the versioned UPDATE now, so the new version can be returned
        return item.getVersion();
    }

    @Transactional
    public void reservePessimistic(Long id, int quantity) {
        items.findByIdForUpdate(id).orElseThrow().reserve(quantity);
    }

    @Transactional
    public void reservePessimisticNoWait(Long id, int quantity) {
        items.findByIdForUpdateNoWait(id).orElseThrow().reserve(quantity);
    }

    @Transactional
    public boolean reserveAtomically(Long id, int quantity) {
        return items.reserveIfAvailable(id, quantity) == 1;
    }
}
