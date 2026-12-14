package lab.jvm.questions;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;

public final class Q39CompressedOopsExample {
    private Q39CompressedOopsExample() {}

    public static void main(String[] args) {
        HotSpotDiagnosticMXBean bean =
                ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        if (bean == null) {
            System.out.println("HotSpot options unavailable"); // valid on other VM implementations
            return;
        }
        System.out.println(bean.getVMOption("UseCompressedOops").getValue()); // actual true/false
        System.out.println(
                bean.getVMOption("ObjectAlignmentInBytes").getValue()); // often 8, not guaranteed
        long referenceCount = 1_000_000L;
        System.out.println(
                referenceCount * (Long.BYTES - Integer.BYTES)); // 4000000 modeled byte difference
    }
}
