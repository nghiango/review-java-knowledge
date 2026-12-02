package lab.jpahibernate.auditing;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;

// Audit annotations without @EntityListeners (and without extending Auditable): nothing fills
// them, and nothing reports an error. The test shows both columns stay null.
@Entity
@Table(name = "unaudited_notes")
public class NoteWithoutListener {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String text;

    @CreatedDate private Instant createdAt;

    @CreatedBy private String createdBy;

    protected NoteWithoutListener() {}

    public NoteWithoutListener(String text) {
        this.text = text;
    }

    public Long getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }
}
