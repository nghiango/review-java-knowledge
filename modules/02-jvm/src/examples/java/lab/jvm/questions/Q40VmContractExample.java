package lab.jvm.questions;

import java.lang.management.ManagementFactory;

public final class Q40VmContractExample {
    private Q40VmContractExample() {}

    public static void main(String[] args) {
        int overflow = Integer.MAX_VALUE + 1;
        if (overflow != Integer.MIN_VALUE) {
            throw new AssertionError("integer semantics violated");
        }
        System.out.println(overflow); // -2147483648; portable Java integer semantics
        System.out.println(System.getProperty("java.vm.name")); // implementation-specific VM name
        System.out.println(
                ManagementFactory.getMemoryPoolMXBeans().stream()
                        .map(pool -> pool.getName())
                        .sorted()
                        .toList()); // pool names are not JVM-spec guarantees
    }
}
