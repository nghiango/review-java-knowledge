package lab.concurrency.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class PublicationExerciseTest {
    private volatile Map<String, Integer> configuration = Map.of();

    @Test
    void publish_volatileSnapshot_exposesCompleteImmutableConfiguration() throws Exception {
        configuration = Map.of();
        var executor = Executors.newSingleThreadExecutor();
        try {
            var reader =
                    executor.submit(
                            () -> {
                                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
                                Map<String, Integer> snapshot = configuration;
                                while (snapshot.isEmpty()) {
                                    if (Thread.currentThread().isInterrupted()
                                            || System.nanoTime() - deadline >= 0) {
                                        throw new AssertionError("publication timed out");
                                    }
                                    Thread.onSpinWait();
                                    snapshot = configuration;
                                }
                                return snapshot;
                            });
            configuration = Map.of("quota", 17, "version", 2);
            assertThat(reader.get(3, TimeUnit.SECONDS))
                    .containsEntry("quota", 17)
                    .containsEntry("version", 2);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
            configuration = Map.of();
        }
    }

    @Test
    void childProcess_staticState_isIsolatedFromParent() throws Exception {
        ProcessProbe.value = 99;
        String classes =
                Path.of(
                                ProcessProbe.class
                                        .getProtectionDomain()
                                        .getCodeSource()
                                        .getLocation()
                                        .toURI())
                        .toString();
        Process child =
                new ProcessBuilder(
                                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                                "-cp",
                                classes,
                                ProcessProbe.class.getName())
                        .redirectErrorStream(true)
                        .start();
        try {
            assertThat(child.waitFor(3, TimeUnit.SECONDS)).isTrue();
            String output =
                    new String(child.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(child.exitValue()).isZero();
            assertThat(output.trim()).isEqualTo("7");
            assertThat(ProcessProbe.value).isEqualTo(99);
        } finally {
            child.destroyForcibly();
            assertThat(child.waitFor(2, TimeUnit.SECONDS)).isTrue();
        }
    }

    public static final class ProcessProbe {
        static int value = 7;

        public static void main(String[] args) {
            System.out.println(value);
        }
    }
}
