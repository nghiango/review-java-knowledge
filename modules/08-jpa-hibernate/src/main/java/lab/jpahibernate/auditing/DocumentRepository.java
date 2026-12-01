package lab.jpahibernate.auditing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    // One SQL statement for all matching rows. Entities already loaded are not updated.
    @Modifying
    @Query("update Document d set d.status = 'ARCHIVED' where d.status = 'DRAFT'")
    int archiveDrafts();

    // Same statement, but flushes pending changes first and clears the persistence context after,
    // so later reads in this transaction load the new values from the database.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Document d set d.status = 'ARCHIVED' where d.status = 'DRAFT'")
    int archiveDraftsAndClear();
}
