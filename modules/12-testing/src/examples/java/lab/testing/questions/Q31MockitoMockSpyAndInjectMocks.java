package lab.testing.questions;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import lab.testing.fulfilment.InventoryClient;
import lab.testing.fulfilment.InventoryResponse;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * Q31: {@code @Mock} versus {@code @Spy} versus {@code @InjectMocks}.
 *
 * <p>A {@code @Mock} is a Byte Buddy proxy with no behaviour: every unstubbed call answers the
 * return type's default. A {@code @Spy} wraps a real instance, so real methods run until stubbed —
 * which is also why a spy is a smell: partially stubbing a real collaborator usually means the
 * class under test owns behaviour it should not. {@code @InjectMocks} asks Mockito to build the
 * system under test itself: it picks the <em>largest</em> constructor, resolves parameters from the
 * declared mocks by type and silently passes {@code null} for types with no matching mock. The
 * example below shows the rare case that produces: a two-arg constructor with one unresolvable
 * parameter yields a service with a {@code null} field and no error. Hand-wiring the SUT with {@code
 * new} makes a missing dependency a compile error instead.
 */
public class Q31MockitoMockSpyAndInjectMocks {

    /** A SUT with two constructors, so @InjectMocks must choose one. */
    static class ReportService {

        private final InventoryClient inventory;
        private final String header;
        private final String constructorUsed;

        ReportService() {
            this.inventory = null;
            this.header = "default";
            this.constructorUsed = "no-arg";
        }

        ReportService(InventoryClient inventory, String header) {
            this.inventory = inventory;
            this.header = header;
            this.constructorUsed = "two-arg";
        }

        String constructorUsed() {
            return constructorUsed;
        }

        InventoryClient inventory() {
            return inventory;
        }

        String header() {
            return header;
        }
    }

    @SuppressWarnings("unused") // Mockito resolves it by type into injectedService's constructor
    @Mock
    private InventoryClient injectedInventory;

    // Mockito picks the *biggest* constructor: ReportService(InventoryClient, String).
    // InventoryClient resolves from the @Mock; String has no matching mock, so it gets null.
    @InjectMocks private ReportService injectedService;

    // Direct calls on the mock are the point here: the demo shows what the proxy answers.
    @SuppressWarnings("DirectInvocationOnMock")
    public static void main(String[] args) throws Exception {
        // --- @Mock: a pure proxy; nothing real runs. ---
        InventoryClient mockClient = mock(InventoryClient.class);
        when(mockClient.lookup("A-1")).thenReturn(new InventoryResponse("A-1", 3));
        int stubbedQty = mockClient.lookup("A-1").available(); // 3
        InventoryResponse unstubbed = mockClient.lookup("B-2"); // null — the proxy's default answer
        verify(mockClient).lookup("A-1");

        // --- @Spy: a proxy that delegates to a real object. ---
        List<String> spyList = spy(new ArrayList<>());
        spyList.add("x"); // the real ArrayList.add runs and is recorded
        int realSize = spyList.size(); // 1

        // when(spy.size()).thenReturn(9) would CALL the real size() while stubbing;
        // doReturn().when(spy) avoids touching the real method — required on spies for
        // methods that must not execute (and on methods that would throw).
        doReturn(9).when(spyList).size();
        int stubbedSize = spyList.size(); // 9

        // --- @InjectMocks: Mockito wires the SUT by reflection. ---
        Q31MockitoMockSpyAndInjectMocks self = new Q31MockitoMockSpyAndInjectMocks();
        try (AutoCloseable mocks = MockitoAnnotations.openMocks(self)) {
            String picked = self.injectedService.constructorUsed(); // "two-arg" — the biggest one
            boolean inventoryInjected = self.injectedService.inventory() != null; // true
            String header = self.injectedService.header(); // null — no String mock existed
            System.out.println("Picked constructor: " + picked); // Picked constructor: two-arg
            System.out.println("Inventory injected: " + inventoryInjected); // true
            System.out.println("Header: " + header); // Header: null — silent, not an error
        }

        // Hand-wiring the same SUT: the constructor signature is checked by javac, so a missing
        // collaborator or a reordered parameter is a compile error, not a silent null.
        ReportService handWired = new ReportService(mockClient, "Inventory report");
        String handWiredHeader = handWired.header(); // "Inventory report"

        System.out.println("Stubbed qty: " + stubbedQty); // 3
        System.out.println("Unstubbed answer: " + unstubbed); // null
        System.out.println("Real spy size: " + realSize); // 1
        System.out.println("Stubbed spy size: " + stubbedSize); // 9
        System.out.println("Hand-wired header: " + handWiredHeader); // Inventory report
    }
}
