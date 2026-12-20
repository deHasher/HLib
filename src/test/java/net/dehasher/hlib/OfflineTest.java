package net.dehasher.hlib;

import net.dehasher.hlib.controller.DNSController;
import org.junit.jupiter.api.BeforeAll;
import org.mockito.MockedStatic;
import org.mockito.stubbing.OngoingStubbing;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mockStatic;

public interface OfflineTest {
	static <T> OngoingStubbing<T> whenStatic(MockedStatic<?> mock, Supplier<T> getter) {
		return mock.when(getter::get);
	}

	@BeforeAll
	static void initializeToolsWithoutDns() {
		try (MockedStatic<DNSController> _ = mockStatic(DNSController.class)) {
			assertFalse(Tools.isDevMode());
		}
	}
}