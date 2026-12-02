package lab.jpahibernate.batching;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "identity_imported_rows")
public class IdentityImportedRow {

    // IDENTITY: the database assigns the ID during INSERT, so Hibernate must run each insert
    // immediately to learn it. That disables JDBC insert batching for this entity.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String payload;

    protected IdentityImportedRow() {}

    public IdentityImportedRow(String payload) {
        this.payload = payload;
    }

    public Long getId() {
        return id;
    }

    public String getPayload() {
        return payload;
    }
}
