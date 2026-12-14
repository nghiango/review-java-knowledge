package lab.jvm.questions;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;

public final class Q34CollectorInventoryExample {
    private Q34CollectorInventoryExample() {}

    public static void main(String[] args) {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            System.out.println(
                    collector.getName()); // active collector beans, not all available GCs
            System.out.println(
                    "collections=" + collector.getCollectionCount()); // may be -1 if undefined
            System.out.println(
                    String.join(",", collector.getMemoryPoolNames())); // implementation dependent
        }
    }
}
