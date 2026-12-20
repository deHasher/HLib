package net.dehasher.hlib.api.command;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand.Invocation;
import com.velocitypowered.api.proxy.Player;
import net.dehasher.hlib.OfflineTest;
import net.dehasher.hlib.data.Permission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HCommandVelocityTest implements OfflineTest {
	private final Invocation invocation = mock(Invocation.class);
	private final TestCommand command = new TestCommand();

	@AfterEach
	void unregister() {
		HCommandVelocity.getRegisteredCommands().remove(command);
	}

	@Test
	void onlyPlaceholderInputIsRejectedWithoutConsumingThePlayersLimit() {
		Player player = mock(Player.class);
		when(player.getUsername()).thenReturn("Alex");
		when(player.hasPermission(command.getPermission())).thenReturn(true);
		when(invocation.source()).thenReturn(player);
		when(invocation.alias()).thenReturn("msg");
		when(invocation.arguments()).thenReturn(new String[]{"<PAPI:player_name>"});
		command.execute(invocation);
		assertNull(command.received);
		assertEquals(0, command.getCount().getOrDefault("Alex", 0));

		String[] original = {"Sam", "Hi<placeholderapi:some", "name>", "there"};
		when(invocation.arguments()).thenReturn(original);
		command.execute(invocation);
		assertEquals(new Received(player, "msg", List.of("Sam", "Hi", "", "there")), command.received);
		assertEquals(1, command.getCount().get("Alex"));
		assertArrayEquals(new String[]{"Sam", "Hi<placeholderapi:some", "name>", "there"}, original);
	}

	@Test
	void consolePassesTrustedArgumentsThroughUnchanged() {
		CommandSource console = mock(CommandSource.class);
		when(invocation.source()).thenReturn(console);
		when(invocation.alias()).thenReturn("msg");
		when(invocation.arguments()).thenReturn(new String[]{"Sam", "<papi:player_name>"});

		command.execute(invocation);

		assertEquals(new Received(console, "msg", List.of("Sam", "<papi:player_name>")), command.received);
	}

	private record Received(CommandSource sender, String alias, List<String> arguments) {}

	private static final class TestCommand extends HCommandVelocity {
		private Received received;

		private TestCommand() {
			super(Permission.CMI_COMMAND_FLYSPEED, "message", List.of("msg"), 0, 1);
		}

		@Override
		protected boolean run(CommandSource source, String alias, String[] arguments) {
			received = new Received(source, alias, List.of(arguments));
			return true;
		}

		@Override
		protected List<String> tab(CommandSource source, String alias, String[] arguments) {
			return List.of();
		}
	}
}