package lab.corejava.questions;

public final class Q72OptionalComposition {
    private Q72OptionalComposition() {}

    public static void main(String[] args) throws Exception {
        var profile = java.util.Optional.of(new Profile(java.util.Optional.of("London")));
        var nested = profile.map(Profile::city); // Optional<Optional<String>>
        var city = profile.flatMap(Profile::city); // Optional<String>
        var missing = profile.map(value -> (String) null); // Optional.empty
        var cities =
                java.util.stream.Stream.of(profile, java.util.Optional.<Profile>empty())
                        .flatMap(java.util.Optional::stream)
                        .flatMap(value -> value.city().stream())
                        .toList();
        System.out.println(cities); // [London]
        if (!nested.orElseThrow().equals(city) || missing.isPresent() || cities.size() != 1)
            throw new AssertionError();
    }

    private record Profile(java.util.Optional<String> city) {}
}
