package lab.corejava.questions;

public final class Q65MultiFieldInvariants {
    private Q65MultiFieldInvariants() {}

    public static void main(String[] args) throws Exception {
        var balances = new Balances(100, 0);
        balances.transfer(30);
        System.out.println(balances.snapshot()); // Pair[from=70, to=30]
        var state = new java.util.concurrent.atomic.AtomicReference<>(new Pair(100, 0));
        Pair changed = state.updateAndGet(old -> new Pair(old.from() - 30, old.to() + 30));
        if (!balances.snapshot().equals(changed) || changed.from() + changed.to() != 100)
            throw new AssertionError();
    }

    private record Pair(int from, int to) {}

    private static final class Balances {
        private int from;
        private int to;

        Balances(int from, int to) {
            this.from = from;
            this.to = to;
        }

        synchronized void transfer(int amount) {
            if (amount <= 0 || amount > from)
                throw new IllegalArgumentException("invalid transfer");
            from -= amount;
            to += amount;
        }

        synchronized Pair snapshot() {
            return new Pair(from, to);
        }
    }
}
