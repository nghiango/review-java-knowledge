package lab.springtransactions.multitenancy;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Ordinary service code: no tenant parameter and no tenant_id column. The routing DataSource
// decides which database each transaction uses.
@Service
public class TenantNoteService {

    private final JdbcTemplate jdbc;

    public TenantNoteService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void addNote(String text) {
        jdbc.update("insert into notes(text) values (?)", text);
    }

    @Transactional(readOnly = true)
    public List<String> notes() {
        return jdbc.queryForList("select text from notes order by id", String.class);
    }
}
