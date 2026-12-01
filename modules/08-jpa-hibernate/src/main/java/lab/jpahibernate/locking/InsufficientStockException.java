package lab.jpahibernate.locking;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(String sku, int available, int requested) {
        super("Cannot reserve %d of %s, only %d left".formatted(requested, sku, available));
    }
}
