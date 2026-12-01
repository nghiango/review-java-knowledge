package lab.jpahibernate.locking;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final EntityManager entityManager;

    public InventoryService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    // Optimistic: no lock while working. The version check at flush detects a concurrent change.
    @Transactional
    public void reserveOptimistic(Long id, int quantity) {
        entityManager.find(InventoryItem.class, id).reserve(quantity);
    }

    // Pessimistic: SELECT ... FOR UPDATE. Other writers wait until this transaction ends.
    @Transactional
    public void reservePessimistic(Long id, int quantity) {
        entityManager
                .find(InventoryItem.class, id, LockModeType.PESSIMISTIC_WRITE)
                .reserve(quantity);
    }

    // Pessimistic without waiting: FOR UPDATE NOWAIT fails at once if another transaction holds it.
    @Transactional
    public void reservePessimisticNoWait(Long id, int quantity) {
        entityManager
                .find(
                        InventoryItem.class,
                        id,
                        LockModeType.PESSIMISTIC_WRITE,
                        Map.of("jakarta.persistence.lock.timeout", 0))
                .reserve(quantity);
    }

    // Atomic: the database checks and changes the row in one statement. No entity is loaded,
    // so managed copies of this row in the current persistence context are now stale.
    @Transactional
    public boolean reserveAtomically(Long id, int quantity) {
        int updated =
                entityManager
                        .createQuery(
                                "update InventoryItem i set i.stock = i.stock - :quantity,"
                                        + " i.version = i.version + 1"
                                        + " where i.id = :id and i.stock >= :quantity")
                        .setParameter("id", id)
                        .setParameter("quantity", quantity)
                        .executeUpdate();
        return updated == 1;
    }
}
