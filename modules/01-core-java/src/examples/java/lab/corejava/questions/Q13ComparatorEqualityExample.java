package lab.corejava.questions;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

public final class Q13ComparatorEqualityExample {
    private Q13ComparatorEqualityExample() {}

    public static void main(String[] args) {
        var first = new Product(101, 2500);
        var second = new Product(202, 2500);
        Comparator<Product> byPrice = Comparator.comparingInt(Product::priceCents);

        boolean equal = first.equals(second); // false: record equality uses id AND priceCents
        int comparison = byPrice.compare(first, second); // 0: prices match
        var products = new TreeSet<>(byPrice);
        boolean firstAdded = products.add(first); // true
        boolean secondAdded = products.add(second); // false: comparison says same element
        boolean containsSecond = products.contains(second); // true, even though it was not added
        int hashedSize = new HashSet<>(List.of(first, second)).size(); // 2
        System.out.println(products.size() + ":" + hashedSize); // "1:2"
        if (equal
                || comparison != 0
                || !firstAdded
                || secondAdded
                || !containsSecond
                || products.size() != 1
                || hashedSize != 2) {
            throw new AssertionError();
        }

        var labels = new TreeMap<Product, String>(byPrice);
        labels.put(first, "first product");
        String replaced = labels.put(second, "second product"); // "first product"
        System.out.println(labels.get(first)); // "second product"
        if (labels.size() != 1
                || !"first product".equals(replaced)
                || !"second product".equals(labels.get(first))) {
            throw new AssertionError();
        }

        Comparator<Product> byPriceThenId = byPrice.thenComparingLong(Product::id);
        var distinctProducts = new TreeSet<>(byPriceThenId);
        distinctProducts.addAll(List.of(first, second));
        System.out.println(
                distinctProducts.size()); // 2: comparison now covers both record components
        if (distinctProducts.size() != 2
                || byPriceThenId.compare(first, second) == 0
                || byPriceThenId.compare(first, new Product(101, 2500)) != 0) {
            throw new AssertionError();
        }

        var display = new ArrayList<>(List.of(first, second));
        display.sort(byPrice);
        System.out.println(display.size()); // 2: sorting a list does not deduplicate ties
        if (display.size() != 2) throw new AssertionError();
    }

    private record Product(long id, int priceCents) {}
}
