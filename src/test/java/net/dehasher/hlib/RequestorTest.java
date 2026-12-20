package net.dehasher.hlib;

import com.google.common.collect.Lists;
import net.dehasher.hlib.api.CooldownKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RequestorTest implements OfflineTest {
	private record Type(String name, boolean isStrict) implements CooldownKey {}

	private static final CooldownKey INVITE = new Type("REQUESTOR_TEST", false);

	@AutoClose
	private final MockedStatic<Scheduler> scheduler = mockStatic(Scheduler.class);
	private final List<Runnable> timers = Lists.newArrayList();
	private final Runnable rejected = mock(Runnable.class);

	@BeforeEach
	void captureScheduledActions() {
		scheduler.when(() -> Scheduler.doAsyncLaterWithId(any(Runnable.class), anyLong())).thenAnswer(call -> {
			timers.add(call.getArgument(0));
			return timers.size();
		});
		scheduler.when(() -> Scheduler.doAsync(any(Runnable.class))).thenAnswer(call -> {
			call.getArgument(0, Runnable.class).run();
			return null;
		});
	}

	@AfterEach
	void removeRequestsAndCooldowns() {
		Requestor.getRequests(INVITE).forEach(Requestor::accept);
		Cooldowner.remove(Cooldowner.key("Alex", "Sam", INVITE.name()), INVITE);
	}

	private Requestor invite(Runnable action) {
		return Requestor.createRequest("Alex", "Sam", INVITE, 30, TimeUnit.SECONDS, action);
	}

	private Requestor current() {
		return Requestor.getRequest("Alex", "Sam", INVITE);
	}

	@ParameterizedTest
	@CsvSource({"30, SECONDS, 600", "1, MINUTES, 1200", "2, HOURS, 144000", "1500, MILLISECONDS, 30", "51, MILLISECONDS, 2", "1, MICROSECONDS, 1"})
	void schedulesInTicksWithoutExpiringBeforeTheRequestedDuration(long time, TimeUnit unit, long ticks) {
		Requestor request = Requestor.createRequest("Alex", "Sam", INVITE, time, unit, rejected);
		assertEquals(time, request.getTime());
		assertSame(unit, request.getTimeUnit());
		scheduler.verify(() -> Scheduler.doAsyncLaterWithId(any(Runnable.class), eq(ticks)));
	}

	@Test
	void lookupUsesTheTypeNameButEnumerationUsesTheActualType() {
		Requestor request = invite(rejected);
		CooldownKey equivalent = new Type(INVITE.name(), false);
		assertSame(request, Requestor.getRequest("Alex", "Sam", equivalent));
		assertNull(Requestor.getRequest("Sam", "Alex", INVITE));
		assertTrue(Requestor.getRequests(equivalent).isEmpty());
		assertEquals(Set.of(request), Requestor.getRequests(INVITE));
		assertSame(request, invite(() -> fail("Duplicate request replaced the handler")));
		assertTrue(Cooldowner.inCooldown(request.getKey(), equivalent));
		assertEquals(1, timers.size());
	}

	@Test
	void staleTimerAndOldHandleCannotRejectOrRemoveANewerInvitation() {
		Requestor first = invite(rejected);
		first.accept();
		scheduler.verify(() -> Scheduler.stop(first.getTask()));
		Runnable secondAction = mock(Runnable.class);
		Requestor second = invite(secondAction);

		timers.getFirst().run();
		first.cancel();
		assertSame(second, current());
		verifyNoInteractions(rejected, secondAction);
		timers.get(1).run();
		assertNull(current());
		verify(secondAction).run();
	}

	@Test
	void cancellationWinsOnlyOnceEvenIfTheScheduledTaskIsAlreadyQueued() {
		Requestor request = invite(rejected);
		request.cancel();
		request.cancel();
		timers.getFirst().run();
		assertNull(current());
		verify(rejected).run();
		scheduler.verify(() -> Scheduler.stop(request.getTask()));
	}

	@Test
	void timeoutRemovesTheRequestBeforeCallingUserCode() {
		invite(() -> {
			assertNull(current());
			invite(rejected);
		});
		timers.getFirst().run();
		assertEquals(2, timers.size());
		assertNotNull(current());
		assertSame(rejected, current().getRunnable());
	}

	@Test
	void failingTimeoutHandlerCannotLeaveAnExpiredRequestRegistered() {
		IllegalStateException failure = new IllegalStateException("Callback failed");
		invite(() -> {
			throw failure;
		});
		assertSame(failure, assertThrows(IllegalStateException.class, timers.getFirst()::run));
		assertNull(current());
	}
}