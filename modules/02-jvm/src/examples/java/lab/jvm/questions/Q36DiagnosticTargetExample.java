package lab.jvm.questions;

import java.lang.management.ManagementFactory;

public final class Q36DiagnosticTargetExample {
    private Q36DiagnosticTargetExample() {}

    public static void main(String[] args) throws java.io.IOException {
        System.out.println("pid=" + ProcessHandle.current().pid()); // PID for local jcmd commands
        System.out.println(
                ManagementFactory.getRuntimeMXBean().getInputArguments()); // actual launch flags
        System.out.println("Press Enter to exit");
        if (args.length == 1 && args[0].equals("--wait")) {
            System.in.read(); // opt-in local inspection only; default invocation never blocks
        }
    }
}
