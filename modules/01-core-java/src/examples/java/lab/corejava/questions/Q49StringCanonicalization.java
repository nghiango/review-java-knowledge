package lab.corejava.questions;

public final class Q49StringCanonicalization {
    private Q49StringCanonicalization() {}

    public static void main(String[] args) throws Exception {
        String literal = "order";
        String constructed = new String(new char[] {'o', 'r', 'd', 'e', 'r'});
        boolean identity = literal == constructed; // false
        boolean canonical = literal == constructed.intern(); // true
        System.out.println(constructed.equals(literal)); // true
        if (identity || !canonical || !constructed.equals(literal)) throw new AssertionError();
    }
}
