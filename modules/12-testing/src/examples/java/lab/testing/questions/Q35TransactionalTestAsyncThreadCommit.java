package lab.testing.questions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Q35: A {@code @Transactional} test triggers an async save on another thread — does the test see
 * the row, and does rollback clean it up?
 *
 * <p>{@code @Transactional} on a test binds one JDBC connection to the <em>test thread</em>. An
 * {@code @Async} method or an {@code executor.submit(...)} runs on a different thread, checks out a
 * <em>different</em> connection, and opens its own transaction. That second transaction is outside
 * the test's rollback scope: when it completes it COMMITS for real, so the row survives the test's
 * rollback and leaks into the shared database. Whether the test's assertion sees the row at all is a
 * race — the worker may not have committed yet (Awaitility fixes the observation, not the leak) —
 * and under READ_COMMITTED the test can only see it <em>after</em> the worker's commit anyway.
 *
 * <p>The rare case worth remembering: on an in-memory single-connection database (H2 with one
 * shared connection, or a store that multiplexes everything through one tx) the worker never gets a
 * second connection, so the whole mechanism is invisible — the suite stays green until it runs
 * against a real container or in parallel. Worse rare case: if the async thread reads rows the test
 * tx wrote but never committed, it sees nothing (READ_COMMITTED) or blocks on the test's locks —
 * deadlock-ish hangs that only appear in CI.
 *
 * <p>This class simulates the mechanism in plain Java: {@code TestTx} is the test-bound
 * transaction, {@code WorkerTx} commits on its own "connection", and rollback is applied to the
 * test transaction only — the committed row remains.
 */
public class Q35TransactionalTestAsyncThreadCommit {

    /** The "database": shared state every connection ultimately writes into on commit. */
    static final class Database {

        private final Map<String, String> committed = new ConcurrentHashMap<>();

        void commitRow(String key, String value) {
            committed.put(key, value);
        }

        boolean contains(String key) {
            return committed.containsKey(key);
        }
    }

    /** One transaction bound to one connection: buffers writes, publishes them only on commit. */
    static final class Tx {

        private final Database db;
        private final Map<String, String> pending = new ConcurrentHashMap<>();
        private volatile boolean committed;

        Tx(Database db) {
            this.db = db;
        }

        void insert(String key, String value) {
            pending.put(key, value); // invisible to other transactions until commit
        }

        void commit() {
            pending.forEach(db::commitRow);
            committed = true;
        }

        void rollback() {
            pending.clear(); // discards only THIS tx's writes — committed work elsewhere is untouched
        }

        boolean sees(String key) {
            // READ_COMMITTED: own pending writes are visible; other tx's pending writes are not
            return pending.containsKey(key) || db.contains(key);
        }

        boolean isCommitted() {
            return committed;
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Database db = new Database();

        // --- The test method: @Transactional binds testTx to the test thread. ---
        Tx testTx = new Tx(db);
        testTx.insert("order-1", "PENDING"); // test's own write: uncommitted, invisible to other tx

        // --- The async boundary: @Async / executor.submit runs on ANOTHER thread. ---
        CountDownLatch workerCommitted = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        var submitted =
                executor.submit(
                        () -> {
                            // different thread → different connection → different tx
                            Tx workerTx = new Tx(db);
                            workerTx.insert("audit-1", "SAVED"); // outside the test's rollback scope
                            workerTx.commit(); // COMMITS for real — the test cannot roll this back
                            workerCommitted.countDown();
                        });
        try {
            submitted.get(5, TimeUnit.SECONDS); // surfaces worker failures instead of hiding them
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException(e);
        }
        workerCommitted.await(5, TimeUnit.SECONDS); // Awaitility's job: wait for the durable effect
        executor.shutdown();

        // --- What the test's assertion sees. ---
        boolean assertionSeesRow = testTx.sees("audit-1"); // true — but only because worker committed first
        // Without the latch/await above this is a race: the row appears only after the worker's
        // commit, so a plain assertThat(...).isTrue() flakes at the scheduling boundary.

        // --- What rollback actually cleans up. ---
        testTx.rollback(); // discards order-1 — and nothing else
        boolean testRowGone = !db.contains("order-1"); // true — rolled back as expected
        boolean workerRowLeaked = db.contains("audit-1"); // true — COMMITTED, survives the test's rollback

        // --- The worse rare case: worker reads the test's uncommitted write. ---
        Tx testTx2 = new Tx(db);
        testTx2.insert("order-2", "PENDING");
        Tx otherTx = new Tx(db);
        boolean workerSeesTestWrite = otherTx.sees("order-2"); // false — READ_COMMITTED hides it
        // In the real DB the worker may instead block on the test tx's row locks → CI-only hangs.

        System.out.println("assertion sees committed row: " + assertionSeesRow); // true (after await)
        System.out.println("test write rolled back: " + testRowGone); // true
        System.out.println("async row leaked past rollback: " + workerRowLeaked); // true
        System.out.println("other tx sees uncommitted test write: " + workerSeesTestWrite); // false

        // Fixes: don't combine @Transactional rollback with cross-thread writes — run the async
        // boundary on a direct/synchronous executor in tests, or let it commit and clean up
        // explicitly (JdbcTestUtils / DELETE in @AfterEach), verified by a second test that
        // asserts the table is empty.
    }
}
