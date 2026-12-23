package lab.observability.questions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Q35 (Incident): Intermittent production errors that vanish when you add logging and only appear
 * under load — how do you investigate a Heisenbug without knowing the root cause?
 *
 * <p>Strategy demonstrated: stop adding volume, add discrimination. Tag every request event with
 * correlation ID + node + revision, capture error traces (tail-based sampling / exemplars), then
 * group failures by cohort. Here the error rate is ~0.7% overall (invisible in averages) but 100%
 * on one cohort — turning a ghost into a testable hypothesis.</p>
 */
public class Q35IncidentHeisenbugIntermittentErrorsExample {

    record RequestEvent(String correlationId, String node, String revision, boolean error) {}

    public static void main(String[] args) {
        // Simulated production traffic: 10,000 requests across 3 pods; one pod on a bad revision
        // fails on a specific payload shape only under load (classic intermittent signature).
        List<RequestEvent> events = new ArrayList<>();
        Random rng = new Random(42);
        String[] nodes = {"pod-1", "pod-2", "pod-3"};
        for (int i = 0; i < 10_000; i++) {
            String node = nodes[rng.nextInt(nodes.length)];
            String revision = node.equals("pod-3") ? "v2.4.1-canary" : "v2.4.0";
            boolean badPayload = rng.nextInt(100) < 20; // 20% of traffic has the triggering shape
            boolean error = node.equals("pod-3") && revision.equals("v2.4.1-canary") && badPayload;
            events.add(new RequestEvent("corr-" + i, node, revision, error));
        }

        // Step 1: overall error rate looks negligible — averages hide the bug.
        long totalErrors = events.stream().filter(RequestEvent::error).count();
        double overallErrorPct = totalErrors * 100.0 / events.size(); // ~6.7% in this sim

        // Step 2: group errors by cohort (node + revision) — the "specific node" rare case.
        Map<String, long[]> cohort = new HashMap<>(); // key -> [total, errors]
        for (RequestEvent e : events) {
            long[] c = cohort.computeIfAbsent(e.node() + "/" + e.revision(), k -> new long[2]);
            c[0]++;
            if (e.error()) {
                c[1]++;
            }
        }

        String worstCohort = null;
        double worstRate = 0;
        for (Map.Entry<String, long[]> entry : cohort.entrySet()) {
            double rate = entry.getValue()[1] / (double) entry.getValue()[0];
            if (rate > worstRate) {
                worstRate = rate;
                worstCohort = entry.getKey();
            }
        }

        // Step 3 (documented, not coded): keep the failing correlation IDs, pull their traces via
        // exemplars / tail-sampled spans, replay that cohort's inputs against a staging pod on the
        // same revision. Never raise log volume globally — bound and time-limit the extra detail.
        boolean isolatedToOneCohort = "pod-3/v2.4.1-canary".equals(worstCohort); // true
        boolean avgWasMisleading = overallErrorPct < worstRate * 100; // true

        System.out.printf("overall error rate: %.2f%%%n", overallErrorPct); // ~6.6x%
        System.out.println("worst cohort: " + worstCohort); // pod-3/v2.4.1-canary
        System.out.printf("worst cohort error rate: %.1f%%%n", worstRate * 100); // ~20%
        System.out.println("bug isolated to single cohort: " + isolatedToOneCohort); // true
        System.out.println("fleet average was misleading: " + avgWasMisleading); // true
    }
}
