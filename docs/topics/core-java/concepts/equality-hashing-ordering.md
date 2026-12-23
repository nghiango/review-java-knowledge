## Equality, hashing and ordering

- `==` compares primitive values or reference identity.
- `equals` defines logical equality. It must be
reflexive, symmetric, transitive, consistent and false for null.

??? example "Example"

    ```java
    String s1 = "hello";
    String s2 = "hello";
    System.out.println(s1 == s2); // true (string pool)
    System.out.println(s1.equals(s2)); // true

    String s3 = new String("hello");
    String s4 = new String("hello");
    System.out.println(s3 == s4); // false (different objects)
    System.out.println(s3.equals(s4)); // true (same content)

    String s5 = "hello";
    String s6 = new String("hello");
    System.out.println(s5 == s6); // false (different objects)
    System.out.println(s5.equals(s6)); // true (same content)
    ```

- Equal objects must have equal hash codes; unequal objects may collide. Equality/hash state used as a HashMap key must not change while stored.
- `Comparable` defines a type's natural order; `Comparator` defines external orders. A sorted set uses
comparison equality (`compare == 0`) for uniqueness, so inconsistency with `equals` can surprise
callers even though Java permits it.

??? example "Example"

    ```java
    public class Person implements Comparable<Person> {
        private final String name;
        private final int age;

        public Person(String name, int age) {
            this.name = name;
            this.age = age;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            Person person = (Person) obj;
            return age == person.age && Objects.equals(name, person.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, age);
        }

        @Override
        public int compareTo(Person other) {
            int nameCompare = name.compareTo(other.name);
            if (nameCompare != 0) return nameCompare;
            return Integer.compare(age, other.age);
        }
    }
    ```

### Comparator consistency with equals

A comparator defines an ordering, but a **zero result also defines equivalence** for sorted
collections. "Consistent with equals" means `compare(a, b) == 0` if and only if `a.equals(b)`
for the values the comparator supports. There are two directions to check:

| Mismatch | What a sorted collection can do |
|---|---|
| Unequal values compare as zero | `TreeSet` rejects a distinct value; `TreeMap` replaces a value under an apparently different key. |
| Equal values compare as nonzero | The tree can retain entries that the general equality-based `Set` or `Map` contract considers duplicates. |

For example, `Product(101, 2500)` and `Product(202, 2500)` are unequal record values.
A comparator using only price returns zero for them, so a `TreeSet` retains just one.
Comparing price and then ID fixes this **specific record**, because those are exactly its
two equality components. Adding an arbitrary tie-breaker is not sufficient for every type:
first decide which fields define equality, then make the zero cases of comparison match.
Fields used in either contract must remain stable while the value is stored.

This is different from sorting a `List`: a price-only comparator can group equally priced
products without removing any. Comparator consistency is strongly recommended, not a compiler
requirement. Intentional alternatives, such as case-insensitive string equivalence, must be
documented; sorted sets/maps using them do not obey the general equality-based collection
contracts when the equivalence differs from `equals`.

[Worked question and executable example](/topics/core-java/questions.md#why-should-comparator-usually-agree-with-equals)
show insertion results, surprising `contains`, map value replacement, and the corrected ordering.

### The contract between `equals` and `hashCode`

- If two objects are equal according to `equals()`, they must have the same hash code.
- If two objects are not equal according to `equals()`, they may or may not have the same hash code.
- If two objects have the same hash code, they are not necessarily equal. Hash collision are allowed.
- If an object's equality-related state doesn't change, its hash code should remain consistent during execution.

![Equals and HashCode Contract](images/equals-hashcode-contract.png)

### How HashMap uses equals and hashCode

![HashMap lookup](images/hashmap-lookup.png)

In a typical HashMap lookup:

1. The key's `hashCode()` is called to determine the bucket index.
2. If multiple keys hash to the same bucket (hash collision), the map uses `equals()` to find the exact key.

The constructor of a HashMap is an array of buckets, where each bucket is a linked list or tree.

From java 8, when a bucket reachs at least 8 elements and array size is equals or greater than 64, the bucket is converted to a tree.

![How HashMap works](images/how-hashmap-works.png)

### Model interview answer

??? question "Sample answer"
    In Java, ==, equals(), and hashCode() serve different purposes.

    The == operator compares values for primitive types and reference identity for objects.

    The equals() method is used to check logical equality. By default, it behaves like reference comparison, but classes such as String override it to compare their contents.

    The hashCode() method generates an integer hash value used by hash-based collections such as HashMap and HashSet.

    The important contract is that if two objects are equal according to equals(), they must return the same hash code. However, two objects with the same hash code are not necessarily equal because hash collisions are possible.

    Therefore, whenever I override equals(), I also override hashCode() using the same equality-defining fields. Otherwise, hash-based collections may behave incorrectly.

    I also avoid modifying fields involved in equality while an object is stored as a key in a HashMap.

### Equality dispatch

Collections (`HashMap`, `List.contains`, `Set.add`) and most callers hold `Object` or generic `T`
references, so logical equality must be an **override** of `boolean equals(Object)`. An overload
such as `boolean equals(BadId)` compiles but is never invoked through those references — it is a
different method. The compiler selects the overload by the *compile-time* parameter type; only
overriding dispatches on the runtime type of the receiver.

Four runnable demonstrations from `Q46EqualityDispatch.java` ([full example and answer](/topics/core-java/questions.md#q46)):

**1. Overload trap — `equals(BadId)` is a different method**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:16:38"
```

`a.equals(b)` on `BadId`-typed variables calls the `equals(BadId)` overload and returns `true`.
The moment the same objects sit behind `Object` references — or inside a `List` — Java dispatches
to `Object.equals` (identity), so both results flip to `false`. `@Override` on the overload would
not compile, which is exactly the check it exists for.

**2. Symmetry break — a subclass cannot add equality state**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:40:93"
```

`Point.equals` uses `instanceof`, so `p.equals(cp)` is `true`. But `ColorPoint` adds `color` to its
equality state, so `cp.equals(p)` is `false` — the parent has no color to compare.
`a.equals(b) != b.equals(a)` violates the symmetry clause, which corrupts `HashSet` membership and
makes `contains` order-dependent.

**3. `getClass()` restricts the domain to one runtime class**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:94:131"
```

Comparing `getClass()` instead of `instanceof` restores symmetry (`p.equals(sub)` and
`sub.equals(p)` are both `false`), but it rejects every subclass — including runtime proxies such
as JPA lazy-loading subclasses and test mocks.

**4. Records are never cross-type equal**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:132:144"
```

`CustomerId(7)` and `InvoiceId(7)` have identical components but are different record types, so
they are not equal. Record equality is final and component-based, which removes the whole
inheritance problem.

#### Best practices

- **Always write `boolean equals(Object)` with `@Override`.** The annotation makes the compiler
  reject an accidental `equals(BadId)` overload instead of silently shipping a method nothing calls.
- **Prefer `final` classes or records for value types.** With no subclass, no one can add equality
  state and break symmetry — the whole problem disappears.
- **Never let a subclass add equality state.** There is no way to extend an instantiable class,
  add a field to `equals`, and keep the contract symmetric (Effective Java, Item 10). If the domain
  genuinely needs it, redesign — e.g. make `color` an attribute outside the equality contract, or
  use composition (`Colored<Point>`) instead of a subtype.
- **If a hierarchy must stay open, define equality once in the root** and keep it `final` there so
  subclasses cannot drift. Do not compare instances of different subtypes as equal.
- **`getClass()` vs `instanceof` is a design choice, not a habit.** `getClass()` is right for
  closed value types; `instanceof` only when cross-subtype equality is intended and the root's
  contract cannot be extended. For JPA entities use a stable business or persistent identity and
  tolerate proxy subclasses.
- **Always pair `equals` with `hashCode`** over the same fields, and keep those fields immutable —
  mutating key state while stored corrupts `HashMap`/`HashSet` lookups
  ([mutable key review](/topics/core-java/code-review.md#mutable-map-key)).
- **Test through the abstractions that matter:** same-concrete-type variables *and* `Object`
  references, `List.contains`/`HashSet` membership, and a symmetry check `a.equals(b) == b.equals(a)`
  across any subclasses.

**Fixed value type — `final` class, `equals(Object)` with `@Override`, paired `hashCode()`**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:146:174"
```

The override dispatches correctly through `Object` references and collection lookups, and `final`
guarantees no subclass can add equality state later.

**Fixed open hierarchy — equality defined once as `final` in the root**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java:176:214"
```

`Account.equals` is `final`, so `VipAccount` cannot add its `tier` to the contract — comparisons
between `Account` and `VipAccount` stay symmetric and consistent.

[Worked interview answer](/topics/core-java/questions.md#q46)
