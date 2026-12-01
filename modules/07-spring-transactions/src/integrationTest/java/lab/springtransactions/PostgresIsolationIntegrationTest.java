package lab.springtransactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicLong;
import lab.springtransactions.questions.IsolationJdbcExample;
import lab.springtransactions.questions.IsolationJdbcExample.Reads;
import lab.testsupport.SharedPostgresContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.transaction.annotation.Isolation;

@DisplayName("PostgreSQL isolation levels observed on two real connections")
class PostgresIsolationIntegrationTest {

    private static final AtomicLong IDS = new AtomicLong();
    private static HikariDataSource dataSource;
    private static IsolationJdbcExample demo;

    @BeforeAll
    static void startDatabase() {
        var postgres = SharedPostgresContainer.instance();
        var config = new HikariConfig();
        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(config);
        demo = new IsolationJdbcExample(dataSource);
        demo.createTables();
    }

    @AfterAll
    static void closePool() {
        dataSource.close();
    }

    private static long newAccount(String owner) {
        long id = IDS.incrementAndGet();
        demo.createAccount(id, owner);
        return id;
    }

    @ParameterizedTest
    @EnumSource(
            value = Isolation.class,
            names = {"READ_UNCOMMITTED", "READ_COMMITTED", "REPEATABLE_READ", "SERIALIZABLE"})
    void uncommittedWrite_isNeverVisible(Isolation isolation) {
        long id = newAccount("dirty");

        assertThat(demo.readWhileAnotherTransactionHoldsUncommittedWrite(id, isolation))
                .isEqualTo(100);
        assertThat(demo.balance(id)).isEqualTo(100);
    }

    @ParameterizedTest
    @EnumSource(
            value = Isolation.class,
            names = {"READ_UNCOMMITTED", "READ_COMMITTED"})
    void statementSnapshots_seeConcurrentCommit(Isolation isolation) {
        long id = newAccount("reread");
        String owner = "phantom-" + isolation;
        newAccount(owner);

        assertThat(demo.rereadRowAfterConcurrentCommit(id, isolation))
                .isEqualTo(new Reads(100, 80));
        assertThat(demo.recountAfterConcurrentInsert(owner, IDS.incrementAndGet(), isolation))
                .isEqualTo(new Reads(1, 2));
    }

    @ParameterizedTest
    @EnumSource(
            value = Isolation.class,
            names = {"REPEATABLE_READ", "SERIALIZABLE"})
    void transactionSnapshot_hidesConcurrentCommit(Isolation isolation) {
        long id = newAccount("reread");
        String owner = "phantom-" + isolation;
        newAccount(owner);

        assertThat(demo.rereadRowAfterConcurrentCommit(id, isolation))
                .isEqualTo(new Reads(100, 100));
        assertThat(demo.recountAfterConcurrentInsert(owner, IDS.incrementAndGet(), isolation))
                .isEqualTo(new Reads(1, 1));
    }

    @Test
    void readCommitted_readModifyWrite_losesConcurrentWithdrawal() {
        long id = newAccount("lost-update");

        assertThat(demo.withdrawWithReadModifyWrite(id, Isolation.READ_COMMITTED)).isEqualTo(90);
    }

    @ParameterizedTest
    @EnumSource(
            value = Isolation.class,
            names = {"REPEATABLE_READ", "SERIALIZABLE"})
    void snapshotLevels_readModifyWrite_failsWithSerializationError(Isolation isolation) {
        long id = newAccount("lost-update");

        assertThatThrownBy(() -> demo.withdrawWithReadModifyWrite(id, isolation))
                .isInstanceOf(ConcurrencyFailureException.class)
                .satisfies(failure -> assertThat(sqlState(failure)).isEqualTo("40001"));
        assertThat(demo.balance(id)).isEqualTo(80);
    }

    @Test
    void readCommitted_atomicUpdate_keepsBothWithdrawals() {
        long id = newAccount("atomic");

        assertThat(demo.withdrawAtomically(id)).isEqualTo(70);
    }

    @ParameterizedTest
    @EnumSource(
            value = Isolation.class,
            names = {"READ_COMMITTED", "REPEATABLE_READ"})
    void belowSerializable_allowsWriteSkew(Isolation isolation) {
        String shift = "skew-" + isolation;
        demo.createDoctors(shift);

        assertThat(demo.bothDoctorsLeave(shift, isolation)).isZero();
    }

    @Test
    void serializable_rejectsWriteSkew_andRetryKeepsOneDoctor() {
        demo.createDoctors("ser-night");

        assertThatThrownBy(() -> demo.bothDoctorsLeave("ser-night", Isolation.SERIALIZABLE))
                .isInstanceOf(ConcurrencyFailureException.class)
                .satisfies(failure -> assertThat(sqlState(failure)).isEqualTo("40001"));
        assertThat(demo.onDuty("ser-night")).isEqualTo(1);

        demo.leaveIfCovered("ser-night", "alice", Isolation.SERIALIZABLE);
        assertThat(demo.onDuty("ser-night")).isEqualTo(1);
    }

    private static String sqlState(Throwable failure) {
        return NestedExceptionUtils.getMostSpecificCause(failure) instanceof SQLException sql
                ? sql.getSQLState()
                : null;
    }
}
