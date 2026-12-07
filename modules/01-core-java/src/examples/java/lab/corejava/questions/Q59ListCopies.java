package lab.corejava.questions;

public final class Q59ListCopies {
    private Q59ListCopies() {}

    public static void main(String[] args) throws Exception {
        String[] array = {"a", "b"};
        var fixed = java.util.Arrays.asList(array);
        var live = java.util.Collections.unmodifiableList(fixed);
        var snapshot = java.util.List.copyOf(fixed);
        fixed.set(0, "changed");
        System.out.println(live.getFirst()); // "changed"
        System.out.println(snapshot.getFirst()); // "a"
        var nullable = java.util.stream.Stream.<String>of((String) null).toList();
        if (!array[0].equals("changed")
                || !snapshot.getFirst().equals("a")
                || nullable.getFirst() != null) {
            throw new AssertionError();
        }
    }
}
