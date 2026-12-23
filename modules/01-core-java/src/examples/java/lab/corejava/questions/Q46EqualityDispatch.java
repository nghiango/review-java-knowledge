package lab.corejava.questions;

import java.util.List;
import java.util.Objects;

public final class Q46EqualityDispatch {
    private Q46EqualityDispatch() {}

    public static void main(String[] args) {
        overloadTrap();
        symmetryBreak();
        getClassRestrictsDomain();
        recordsAreNotCrossTypeEqual();
        fixedValueType();
        rootDefinedEquality();
    }

    private static final class BadId {
        private final long id;

        BadId(long id) {
            this.id = id;
        }

        // Overload, not an override: missing @Override, parameter type is not Object.
        public boolean equals(BadId other) {
            return other != null && id == other.id;
        }
    }

    // equals(BadId) is an overload, not an override: Object references never reach it.
    private static void overloadTrap() {
        BadId a = new BadId(7);
        BadId b = new BadId(7);
        System.out.println(a.equals(b)); // true: compile-time type BadId picks the overload
        Object aRef = a;
        Object bRef = b;
        System.out.println(aRef.equals(bRef)); // false: Object.equals (identity) is dispatched
        System.out.println(List.of(a).contains(b)); // false: List holds Object references
    }

    private static class Point {
        private final int x;
        private final int y;

        Point(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof Point other)) {
                return false;
            }
            return x == other.x && y == other.y;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y);
        }
    }

    private static final class ColorPoint extends Point {
        private final String color;

        ColorPoint(int x, int y, String color) {
            super(x, y);
            this.color = color;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof ColorPoint other)) {
                return false;
            }
            return super.equals(other) && color.equals(other.color);
        }

        @Override
        public int hashCode() {
            return Objects.hash(super.hashCode(), color);
        }
    }

    // instanceof in the parent accepts the child; the child's extra field rejects the parent.
    private static void symmetryBreak() {
        Point p = new Point(1, 2);
        ColorPoint cp = new ColorPoint(1, 2, "red");
        System.out.println(p.equals(cp)); // true: instanceof accepts the subclass
        System.out.println(cp.equals(p)); // false: parent lacks the color field -> asymmetric
    }

    private static class StrictPoint {
        private final int x;
        private final int y;

        StrictPoint(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object obj) {
            if (obj == null || getClass() != obj.getClass()) {
                return false;
            }
            StrictPoint other = (StrictPoint) obj;
            return x == other.x && y == other.y;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y);
        }
    }

    private static final class StrictSubPoint extends StrictPoint {
        StrictSubPoint(int x, int y) {
            super(x, y);
        }
    }

    // getClass() keeps symmetry but rejects every subclass, including proxies.
    private static void getClassRestrictsDomain() {
        StrictPoint p = new StrictPoint(1, 2);
        StrictPoint sub = new StrictSubPoint(1, 2);
        System.out.println(p.equals(sub)); // false: different runtime classes
        System.out.println(sub.equals(p)); // false: symmetric again
    }

    private record CustomerId(long id) {}

    private record InvoiceId(long id) {}

    // Records with identical components but different record types are never equal.
    private static void recordsAreNotCrossTypeEqual() {
        Object first = new CustomerId(7);
        Object equal = new CustomerId(7);
        Object otherType = new InvoiceId(7);
        System.out.println(first.equals(equal)); // true: same record type and components
        System.out.println(first.equals(otherType)); // false: different record type
    }

    // Corrected value type: final class, equals(Object) with @Override, paired hashCode.
    private static final class GoodId {
        private final long id;

        GoodId(long id) {
            this.id = id;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof GoodId other)) {
                return false;
            }
            return id == other.id;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(id);
        }
    }

    // A final value type with a real override works correctly through Object references.
    private static void fixedValueType() {
        Object aRef = new GoodId(7);
        Object bRef = new GoodId(7);
        System.out.println(aRef.equals(bRef)); // true: override dispatches through Object
        System.out.println(List.of(new GoodId(7)).contains(new GoodId(7))); // true
    }

    // Open hierarchy: equality is defined once in the root and final, so subclasses cannot drift.
    // VipAccount.tier is deliberately outside the equality contract.
    private static class Account {
        private final String accountNumber;

        Account(String accountNumber) {
            this.accountNumber = accountNumber;
        }

        @Override
        public final boolean equals(Object obj) {
            if (!(obj instanceof Account other)) {
                return false;
            }
            return accountNumber.equals(other.accountNumber);
        }

        @Override
        public final int hashCode() {
            return accountNumber.hashCode();
        }
    }

    private static final class VipAccount extends Account {
        private final int tier;

        VipAccount(String accountNumber, int tier) {
            super(accountNumber);
            this.tier = tier;
        }
    }

    // Final root equality over a stable identity keeps subclass comparisons symmetric.
    private static void rootDefinedEquality() {
        Account base = new Account("A1");
        Account vip = new VipAccount("A1", 9);
        System.out.println(base.equals(vip)); // true: same identity, final root equality
        System.out.println(vip.equals(base)); // true: symmetric, subclass cannot drift
    }
}
