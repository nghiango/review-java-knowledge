package lab.jvm.questions;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.util.List;

public final class Q32CodeCacheExample {
    private Q32CodeCacheExample() {}

    public static void main(String[] args) {
        List<MemoryPoolMXBean> pools =
                ManagementFactory.getMemoryPoolMXBeans().stream()
                        .filter(
                                pool ->
                                        pool.getName().startsWith("CodeHeap")
                                                || pool.getName().equals("Code Cache"))
                        .toList();
        for (MemoryPoolMXBean pool : pools) {
            System.out.println(pool.getName() + ":" + pool.getType()); // HotSpot: Non-heap memory
            System.out.println(pool.getUsage()); // measured bytes, not a portable fixed size
            if (pool.getUsage().getUsed() < 0) {
                throw new AssertionError("invalid code cache usage");
            }
        }
        System.out.println("codePools=" + pools.size()); // VM/configuration dependent; may be zero
    }
}
