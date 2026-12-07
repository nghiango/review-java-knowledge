package lab.corejava.questions;

public final class Q31RuntimeTooling {
    private Q31RuntimeTooling() {}

    public static void main(String[] args) {
        boolean runtimeAvailable =
                Runtime.version().feature() >= 21; // true on the baseline runtime
        boolean compilerAvailable =
                javax.tools.ToolProvider.getSystemJavaCompiler() != null; // true on a full JDK
        System.out.println(runtimeAvailable); // true
        System.out.println(compilerAvailable); // runtime-image dependent
    }
}
