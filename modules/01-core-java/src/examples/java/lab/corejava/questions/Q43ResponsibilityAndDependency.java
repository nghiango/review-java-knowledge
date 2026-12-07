package lab.corejava.questions;

public final class Q43ResponsibilityAndDependency {
    private Q43ResponsibilityAndDependency() {}

    public static void main(String[] args) throws Exception {
        var stored = new java.util.ArrayList<String>();
        var service = new Registration(stored::add);
        service.register("customer-7");
        System.out.println(stored); // [customer-7]
        if (!stored.equals(java.util.List.of("customer-7"))) throw new AssertionError();
    }

    private record Registration(java.util.function.Consumer<String> repository) {
        void register(String id) {
            if (id.isBlank()) throw new IllegalArgumentException("id required");
            repository.accept(id);
        }
    }
}
