package lab.jpahibernate.batching;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

@Entity
@Table(name = "imported_rows")
public class ImportedRow {

    // A pooled sequence lets Hibernate assign 50 IDs per database call and still batch inserts.
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "imported_rows_seq")
    @SequenceGenerator(name = "imported_rows_seq", allocationSize = 50)
    private Long id;

    private String payload;

    protected ImportedRow() {}

    public ImportedRow(String payload) {
        this.payload = payload;
    }

    public Long getId() {
        return id;
    }

    public String getPayload() {
        return payload;
    }
}
