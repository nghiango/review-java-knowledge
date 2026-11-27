package lab.jvm.examples;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MemoryLeaksDemo {

    private MemoryLeaksDemo() {}

    // 1. Unbounded cache: every entry is a strong ref, nothing evicts.
    private static final Map<String, byte[]> UNBOUNDED_CACHE = new HashMap<>();

    static void unboundedCache(String key) {
        UNBOUNDED_CACHE.put(key, new byte[1024 * 1024]); // retained until OOM
        // Fix: bounded cache with eviction, e.g. Caffeine.newBuilder().maximumSize(...)
    }

    // 2. Lapsed listener: publisher outlives the subscriber.
    interface EventBus {
        void register(Object listener);
        void unregister(Object listener);
    }

    static final class SimpleBus implements EventBus {
        private final java.util.List<Object> listeners = new CopyOnWriteArrayList<>();

        @Override public void register(Object listener) { listeners.add(listener); }
        @Override public void unregister(Object listener) { listeners.remove(listener); }
    }

    static void lapsedListener(EventBus bus) {
        Object screen = new byte[1024 * 1024];
        bus.register(screen);   // screen pinned by bus forever
        // Fix: bus.unregister(screen) on close / @PreDestroy
    }

    // 3. Unclosed resource stays reachable via pool internals.
    static void unclosedResource() throws Exception {
        var in = MemoryLeaksDemo.class.getResourceAsStream("/data.csv"); // wrapper stays open
        // Fix: try (var r = in) { ... }
        if (in != null) {
            in.close();
        }
    }

    // 4. ThreadLocal in a pooled thread: value survives the request.
    private static final ThreadLocal<byte[]> REQUEST_CONTEXT = new ThreadLocal<>();

    static void threadLocalPooled() {
        REQUEST_CONTEXT.set(new byte[1024 * 1024]);
        try {
            // ... handle request ...
        } finally {
            REQUEST_CONTEXT.remove(); // mandatory: thread returns to pool alive
        }
    }

    // 5. ClassLoader retention: any strong ref from a parent loader pins the child loader.
    static ClassLoader createPinnedLoader() {
        ClassLoader plugin = new ClassLoader(ClassLoader.getSystemClassLoader()) {};
        UNBOUNDED_CACHE.put("plugin", plugin.getClass().getName().getBytes());
        return plugin; // caller pinning 'plugin' pins everything it loaded; see ClassLoaderLeakDemo
    }

    // 6. Inner-class capture: anonymous listener holds the enclosing instance.
    static final class BigService {
        private final byte[] state = new byte[1024 * 1024];

        Runnable createCallback() {
            return new Runnable() { // captures BigService.this
                @Override public void run() { System.out.println(state.length); }
            };
        }
        // Fix: static nested class + explicit dependency
    }

    // 7. Mutable key in a hashed collection: entry becomes unreachable to remove() but retained.
    static final class MutableKey {
        private int id;
        MutableKey(int id) { this.id = id; }
        void setId(int id) { this.id = id; }
        @Override public int hashCode() { return id; }
        @Override public boolean equals(Object o) {
            return o instanceof MutableKey other && other.id == id;
        }
    }

    static void mutableKeyLeak() {
        Set<MutableKey> set = new HashSet<>();
        MutableKey k = new MutableKey(1);
        set.add(k);
        k.setId(2);                 // k now hashes to a different bucket
        set.remove(k);              // false: never found, still retained
    }

    // 8. Heap-pinned native memory: direct buffer freed only when its tiny wrapper is GC'd.
    static java.nio.ByteBuffer heapPinnedNative() {
        return java.nio.ByteBuffer.allocateDirect(64 * 1024 * 1024);
        // Wrapper is ~100B on heap; the 64MB native block lives until GC + cleaner.
        // Fix: pool direct buffers or use a Cleaner/try-with-resources buffer API.
    }

    public static void main(String[] args) {
        System.out.println("See each static method for one leak pattern + fix.");
    }
}
