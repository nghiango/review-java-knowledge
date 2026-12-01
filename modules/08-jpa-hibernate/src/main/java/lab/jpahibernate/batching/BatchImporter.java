package lab.jpahibernate.batching;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BatchImporter {

    // Keep equal to hibernate.jdbc.batch_size so each flush sends one full JDBC batch.
    static final int CHUNK_SIZE = 50;

    private final EntityManager entityManager;

    public BatchImporter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional
    public void importRows(List<String> payloads) {
        for (int i = 0; i < payloads.size(); i++) {
            entityManager.persist(new ImportedRow(payloads.get(i)));
            if ((i + 1) % CHUNK_SIZE == 0) {
                entityManager.flush(); // send this chunk's inserts as a JDBC batch
                entityManager.clear(); // drop the chunk from memory: entities and snapshots
            }
        }
        entityManager.flush();
        entityManager.clear();
    }
}
