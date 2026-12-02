package lab.jpahibernate.locking;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    // Optimistic locking needs no repository method: findById + @Version on the entity is enough.

    // Pessimistic: SELECT ... FOR UPDATE. Waits while another transaction holds the row.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItem i where i.id = :id")
    Optional<InventoryItem> findByIdForUpdate(Long id);

    // Pessimistic without waiting: lock timeout 0 becomes FOR UPDATE NOWAIT on PostgreSQL.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "0"))
    @Query("select i from InventoryItem i where i.id = :id")
    Optional<InventoryItem> findByIdForUpdateNoWait(Long id);

    // Atomic: check and change in one statement. Clear afterwards so loaded copies are not stale.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "update InventoryItem i set i.stock = i.stock - :quantity, i.version = i.version + 1"
                    + " where i.id = :id and i.stock >= :quantity")
    int reserveIfAvailable(Long id, int quantity);
}
