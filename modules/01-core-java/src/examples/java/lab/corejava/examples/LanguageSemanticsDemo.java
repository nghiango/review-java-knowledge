package lab.corejava.examples;

import java.util.List;

public final class LanguageSemanticsDemo {

    private LanguageSemanticsDemo() {}

    // var: compiles to the inferred static type; erased at compile time (var is NOT dynamic typing).
    static void varRules() {
        var list = List.of("a", "b");     // inferred: List<String>
        var n = 42;                       // inferred: int
        // var x;                          // ERROR: initializer required
        // var is legal only for locals, for-loops, try-with-resources
        // — never fields, parameters, or return types.
        var s = list.get(0);              // List<String> element -> String
        System.out.println(s.getClass());
    }

    // Pass-by-value: Java copies the reference VALUE, not the object and not the variable.
    static void passByValue() {
        var sb = new StringBuilder("a");
        mutate(sb);          // caller's object IS mutated: reference copy points to same object
        reseat(sb);          // caller's reference NOT reseated: callee got a copy
        System.out.println(sb); // "aX" — mutated, not reseated
    }

    static void mutate(StringBuilder b) {
        b.append("X");       // visible to caller (same object)
    }

    static void reseat(StringBuilder b) {
        b = new StringBuilder("other"); // only the local copy is redirected
    }

    // static init order: static blocks/fields run in textual order when the class initializes.
    private static int counter = initCounter(); // step 1: static field initializer
    static {
        counter += 10;                          // step 2: static block, runs next
    }

    private static int initCounter() {
        return 5;
    }

    // static nested class holds NO reference to the enclosing instance (vs inner class which does).
    static final class Nested {
        // can be instantiated without an outer instance; no accidental retention
    }

    public static void main(String[] args) {
        varRules();
        passByValue();
        System.out.println(counter); // 15 (5 + 10)
    }
}
