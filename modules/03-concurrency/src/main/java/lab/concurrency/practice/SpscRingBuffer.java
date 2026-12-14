package lab.concurrency.practice;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class SpscRingBuffer<E> {
    private final Object[] buffer;
    private final int mask;
    private final AtomicLong head = new AtomicLong();
    private final AtomicLong tail = new AtomicLong();

    public SpscRingBuffer(int capacity) {
        if (capacity <= 0 || (capacity & (capacity - 1)) != 0) {
            throw new IllegalArgumentException("capacity must be a positive power of two");
        }
        buffer = new Object[capacity];
        mask = capacity - 1;
    }

    public boolean offer(E item) {
        Objects.requireNonNull(item, "item");
        long currentTail = tail.get();
        if (currentTail - head.get() >= buffer.length) {
            return false;
        }
        buffer[(int) (currentTail & mask)] = item;
        tail.lazySet(currentTail + 1);
        return true;
    }

    @SuppressWarnings("unchecked")
    public E poll() {
        long currentHead = head.get();
        if (currentHead == tail.get()) {
            return null;
        }
        int index = (int) (currentHead & mask);
        E item = (E) buffer[index];
        buffer[index] = null;
        head.lazySet(currentHead + 1);
        return item;
    }
}
