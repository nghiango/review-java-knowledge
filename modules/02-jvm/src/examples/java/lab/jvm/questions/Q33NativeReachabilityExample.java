package lab.jvm.questions;

public final class Q33NativeReachabilityExample {
    private Q33NativeReachabilityExample() {}

    public static final class InvoiceFormatter {
        public InvoiceFormatter() {}

        public String format() {
            return "invoice-ready";
        }
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        String className = args.length == 0 ? InvoiceFormatter.class.getName() : args[0];
        Class<?> type = Class.forName(className);
        Object formatter = type.getConstructor().newInstance();
        Object result = type.getMethod("format").invoke(formatter);
        if (!"invoice-ready".equals(result)) {
            throw new AssertionError("unexpected formatter output");
        }
        System.out.println(
                result); // invoice-ready on the JVM; native-image metadata needs validation
    }
}
