package lab.jvm.questions;

import java.util.ArrayDeque;

public final class Q38PromotionWorkloadExample {
    private Q38PromotionWorkloadExample() {}

    public static void main(String[] args) {
        ArrayDeque<byte[]> window = new ArrayDeque<>();
        long processed = 0;
        for (int batch = 0; batch < 128; batch++) {
            byte[] payload = new byte[16 * 1024];
            payload[0] = (byte) batch;
            window.addLast(payload);
            if (window.size() > 8) {
                window.removeFirst();
            }
            processed += payload.length;
        }
        if (window.size() != 8 || processed != 2_097_152L) {
            throw new AssertionError("unexpected retention window");
        }
        System.out.println(window.size()); // 8 retained arrays; actual GC/ages are not asserted
        System.out.println(processed); // 2097152 allocated payload bytes, excluding headers
    }
}
