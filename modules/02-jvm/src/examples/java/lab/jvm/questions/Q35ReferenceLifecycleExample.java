package lab.jvm.questions;

import java.lang.ref.Cleaner;
import java.lang.ref.PhantomReference;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicInteger;

public final class Q35ReferenceLifecycleExample {
    private Q35ReferenceLifecycleExample() {}

    public static void main(String[] args) {
        Object owner = new Object();
        ReferenceQueue<Object> queue = new ReferenceQueue<>();
        SoftReference<Object> soft = new SoftReference<>(owner);
        WeakReference<Object> weak = new WeakReference<>(owner, queue);
        PhantomReference<Object> phantom = new PhantomReference<>(owner, queue);
        try {
            if (!soft.refersTo(owner) || !weak.refersTo(owner) || phantom.get() != null) {
                throw new AssertionError("unexpected reference semantics");
            }
            weak.clear(); // deterministic API action, not evidence of collection
            if (weak.get() != null
                    || queue.poll() != null
                    || !weak.enqueue()
                    || !weak.equals(queue.poll())) {
                throw new AssertionError("unexpected explicit enqueue behavior");
            }
            AtomicInteger releases = new AtomicInteger();
            Cleaner.Cleanable cleanable =
                    Cleaner.create().register(owner, releases::incrementAndGet);
            cleanable.clean();
            cleanable.clean();
            if (releases.get() != 1) {
                throw new AssertionError("cleanup must run once");
            }
            System.out.println(
                    releases.get()); // 1; no System.gc(), timing assumptions, or resource leak
        } finally {
            Reference.reachabilityFence(owner);
        }
    }
}
