package lab.springtransactions.questions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.IntSupplier;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * PostgreSQL isolation harness: T1 runs on the calling thread, T2 on a second thread and a second
 * pooled connection. Every interleaving is forced with explicit hand-offs, never with sleeps.
 */
public class IsolationJdbcExample {
    private final JdbcTemplate jdbc;
    private final DataSourceTransactionManager manager;

    public IsolationJdbcExample(DataSource dataSource) {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.setQueryTimeout(5);
        manager = new DataSourceTransactionManager(dataSource);
    }

    public record Reads(int first, int second) {}

    public void createTables() {
        jdbc.execute(
                "create table isolation_account (id bigint primary key,"
                        + " owner varchar(50) not null, balance integer not null)");
        jdbc.execute(
                "create table isolation_doctor (name varchar(50) primary key,"
                        + " shift varchar(50) not null, on_duty boolean not null)");
    }

    public void createAccount(long id, String owner) {
        jdbc.update(
                "insert into isolation_account(id, owner, balance) values (?, ?, 100)", id, owner);
    }

    public void createDoctors(String shift) {
        for (String doctor : new String[] {"alice", "bob"}) {
            jdbc.update(
                    "insert into isolation_doctor(name, shift, on_duty) values (?, ?, true)",
                    shift + ":" + doctor,
                    shift);
        }
    }

    // Scenario 1: T2 writes 50 and keeps it uncommitted while T1 reads, then T2 rolls back.
    public int readWhileAnotherTransactionHoldsUncommittedWrite(long id, Isolation isolation) {
        requireNoCallerTransaction();
        var written = new CountDownLatch(1);
        var readDone = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<?> writer =
                    executor.submit(
                            () ->
                                    transaction(Isolation.DEFAULT)
                                            .executeWithoutResult(
                                                    status -> {
                                                        jdbc.update(
                                                                "update isolation_account set balance = 50 where id = ?",
                                                                id);
                                                        written.countDown();
                                                        await(readDone);
                                                        status.setRollbackOnly();
                                                    }));
            await(written);
            int seen = transaction(isolation).execute(status -> balance(id));
            readDone.countDown();
            join(writer);
            return seen;
        }
    }

    // Scenario 2: T1 reads a row, T2 updates it to 80 and commits, T1 reads the row again.
    public Reads rereadRowAfterConcurrentCommit(long id, Isolation isolation) {
        return readTwiceAroundConcurrentCommit(
                isolation,
                () -> balance(id),
                () -> jdbc.update("update isolation_account set balance = 80 where id = ?", id));
    }

    // Scenario 3: T1 counts an owner's accounts, T2 inserts one more and commits, T1 counts again.
    public Reads recountAfterConcurrentInsert(String owner, long newId, Isolation isolation) {
        return readTwiceAroundConcurrentCommit(
                isolation,
                () -> accountCount(owner),
                () ->
                        jdbc.update(
                                "insert into isolation_account(id, owner, balance) values (?, ?, 100)",
                                newId,
                                owner));
    }

    // Scenario 4 (broken): T1 reads, T2 withdraws 20 and commits, T1 writes its stale "read - 10".
    public int withdrawWithReadModifyWrite(long id, Isolation isolation) {
        requireNoCallerTransaction();
        try (var executor = Executors.newSingleThreadExecutor()) {
            transaction(isolation)
                    .executeWithoutResult(
                            status -> {
                                int seen = balance(id);
                                commitConcurrently(
                                        executor, Isolation.DEFAULT, () -> withdraw(id, 20));
                                jdbc.update(
                                        "update isolation_account set balance = ? where id = ?",
                                        seen - 10,
                                        id);
                            });
        }
        return balance(id);
    }

    // Scenario 4 (fixed): the database computes the new value from the latest committed row.
    public int withdrawAtomically(long id) {
        requireNoCallerTransaction();
        try (var executor = Executors.newSingleThreadExecutor()) {
            transaction(Isolation.READ_COMMITTED)
                    .executeWithoutResult(
                            status -> {
                                balance(id);
                                commitConcurrently(
                                        executor, Isolation.DEFAULT, () -> withdraw(id, 20));
                                withdraw(id, 10);
                            });
        }
        return balance(id);
    }

    // Scenario 5: both doctors check "someone else is on duty" before either one leaves.
    public int bothDoctorsLeave(String shift, Isolation isolation) {
        requireNoCallerTransaction();
        try (var executor = Executors.newSingleThreadExecutor()) {
            transaction(isolation)
                    .executeWithoutResult(
                            status -> {
                                if (onDuty(shift) > 1) {
                                    commitConcurrently(
                                            executor,
                                            isolation,
                                            () -> leaveIfCovered(shift, "bob"));
                                    goOffDuty(shift, "alice");
                                }
                            });
        }
        return onDuty(shift);
    }

    // Retry body for scenario 5: rerun the whole decision in a fresh transaction.
    public void leaveIfCovered(String shift, String doctor, Isolation isolation) {
        transaction(isolation).executeWithoutResult(status -> leaveIfCovered(shift, doctor));
    }

    public int onDuty(String shift) {
        return jdbc.queryForObject(
                "select count(*) from isolation_doctor where shift = ? and on_duty",
                Integer.class,
                shift);
    }

    public int balance(long id) {
        return jdbc.queryForObject(
                "select balance from isolation_account where id = ?", Integer.class, id);
    }

    private int accountCount(String owner) {
        return jdbc.queryForObject(
                "select count(*) from isolation_account where owner = ?", Integer.class, owner);
    }

    private void withdraw(long id, int amount) {
        jdbc.update("update isolation_account set balance = balance - ? where id = ?", amount, id);
    }

    private void leaveIfCovered(String shift, String doctor) {
        if (onDuty(shift) > 1) {
            goOffDuty(shift, doctor);
        }
    }

    private void goOffDuty(String shift, String doctor) {
        jdbc.update(
                "update isolation_doctor set on_duty = false where name = ?", shift + ":" + doctor);
    }

    private Reads readTwiceAroundConcurrentCommit(
            Isolation isolation, IntSupplier read, Runnable concurrentWrite) {
        requireNoCallerTransaction();
        var reader = transaction(isolation);
        reader.setReadOnly(true);
        try (var executor = Executors.newSingleThreadExecutor()) {
            return reader.execute(
                    status -> {
                        int first = read.getAsInt();
                        commitConcurrently(executor, Isolation.DEFAULT, concurrentWrite);
                        return new Reads(first, read.getAsInt());
                    });
        }
    }

    // Runs T2 to completion (commit) on another connection while T1 stays open on this thread.
    private void commitConcurrently(ExecutorService executor, Isolation isolation, Runnable work) {
        join(executor.submit(() -> transaction(isolation).executeWithoutResult(s -> work.run())));
    }

    private TransactionTemplate transaction(Isolation isolation) {
        var template = new TransactionTemplate(manager);
        template.setIsolationLevel(isolation.value());
        template.setTimeout(10);
        return template;
    }

    private static void requireNoCallerTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Run outside an existing transaction");
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Other transaction did not reach its step");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting", interrupted);
        }
    }

    private static void join(Future<?> other) {
        try {
            other.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            other.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting", interrupted);
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Other transaction failed", failure);
        } catch (TimeoutException timeout) {
            other.cancel(true);
            throw new IllegalStateException("Other transaction timed out", timeout);
        }
    }
}
