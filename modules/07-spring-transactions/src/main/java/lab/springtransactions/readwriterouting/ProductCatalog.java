package lab.springtransactions.readwriterouting;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductCatalog {

    private final JdbcTemplate jdbc;

    public ProductCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // readOnly = true is the routing signal: this read may go to the replica.
    @Transactional(readOnly = true)
    public String productName(long id) {
        return jdbc.queryForObject("select name from products where id = ?", String.class, id);
    }

    // A write transaction always goes to the primary.
    @Transactional
    public void rename(long id, String name) {
        jdbc.update("update products set name = ? where id = ?", name, id);
    }

    // Read inside a write transaction: also the primary, so it sees this transaction's own write.
    @Transactional
    public String renameAndRead(long id, String name) {
        rename(id, name);
        return jdbc.queryForObject("select name from products where id = ?", String.class, id);
    }
}
