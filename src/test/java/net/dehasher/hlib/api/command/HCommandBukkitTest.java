package net.dehasher.hlib.api.command;

import com.google.common.collect.Lists;
import net.dehasher.hlib.Cooldowner;
import net.dehasher.hlib.OfflineTest;
import net.dehasher.hlib.Scheduler;
import net.dehasher.hlib.api.PermissionNode;
import net.dehasher.hlib.config.Info;
import net.dehasher.hlib.data.Cooldown;
import net.dehasher.hlib.data.Permission;
import net.dehasher.hlib.platform.bukkit.HLib;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import java.io.File;
import java.util.List;
import java.util.Set;
import static net.dehasher.hlib.OfflineTest.whenStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HCommandBukkitTest implements OfflineTest {
	private static final PermissionNode NODE = Permission.CMI_COMMAND_FLYSPEED;
	private static final String NAME = "Alex";
	private final Player player = mock(Player.class);
	private final String cooldown = Cooldowner.key(NAME, NODE.getValue());
	private TestCommand command;

	@BeforeEach
	void setUp(@TempDir File directory) {
		when(player.getName()).thenReturn(NAME);
		HLib plugin = mock(HLib.class);
		when(plugin.getDataFolder()).thenReturn(directory);
		try (MockedStatic<HLib> hlib = mockStatic(HLib.class)) {
			whenStatic(hlib, HLib::getInstance).thenReturn(plugin);
			command = new TestCommand(NODE);
		}
	}

	@AfterEach
	void clearState() {
		if (command != null) HCommandBukkit.getRegisteredCommands().remove(command);
		Cooldowner.remove(cooldown, Cooldown.SYSTEM_COMMAND);
	}

	@Test
	void permissionIsIndependentOfAliasesAndCannotBeReplaced() {
		assertSame(NODE, command.getPermissionNode());
		assertTrue(command.getAliases().containsAll(List.of("fly", "адн", "ызуув")));
		command.setPermission(NODE.getValue());
		assertThrows(IllegalArgumentException.class, () -> command.setPermission("example.speed"));
		assertThrows(IllegalArgumentException.class, () -> command.setPermission(null));
		assertEquals(NODE.getValue(), command.getPermission());

		Set<HCommandBukkit> registered = Set.copyOf(HCommandBukkit.getRegisteredCommands());
		assertThrows(NullPointerException.class, () -> new TestCommand(null));
		assertEquals(registered, HCommandBukkit.getRegisteredCommands());
	}

	@Test
	void consoleReceivesActualHandlerResultAndOnlySuccessfulUsesAreCounted() {
		CommandSender console = mock(CommandSender.class);
		String[] arguments = {"Alex", "2"};
		when(command.handler.execute(console, "fly", arguments)).thenReturn(false, true, true);

		assertFalse(command.execute(console, "fly", arguments));
		assertEquals(0, command.getCount().getOrDefault(Info.consoleName, 0));
		assertTrue(command.execute(console, "fly", arguments));
		assertTrue(command.execute(console, "fly", arguments));
		assertEquals(2, command.getCount().get(Info.consoleName));
		verify(command.handler, times(3)).execute(console, "fly", arguments);
	}

	@Test
	void deniedPermissionAndRefusedHandlerLeaveQuotaAndCooldownAvailable() {
		String[] arguments = {"2"};
		when(command.handler.execute(player, "fly", arguments)).thenReturn(false, true);

		assertFalse(command.execute(player, "fly", arguments));
		verifyNoInteractions(command.handler);
		when(player.hasPermission(NODE.getValue())).thenReturn(true);
		assertFalse(command.execute(player, "fly", arguments));
		assertEquals(0, command.getCount().getOrDefault(NAME, 0));
		assertFalse(Cooldowner.inCooldown(cooldown, Cooldown.SYSTEM_COMMAND));

		assertTrue(command.execute(player, "fly", arguments));
		assertEquals(1, command.getCount().get(NAME));
		assertTrue(Cooldowner.inCooldown(cooldown, Cooldown.SYSTEM_COMMAND));
		verify(command.handler, times(2)).execute(player, "fly", arguments);
	}

	@Test
	void handlerFailurePropagatesWithoutConsumingQuotaOrStartingCooldown() {
		when(player.hasPermission(NODE.getValue())).thenReturn(true);
		IllegalStateException failure = new IllegalStateException("reward unavailable");
		when(command.handler.execute(player, "fly", new String[0])).thenThrow(failure);

		assertSame(failure, assertThrows(IllegalStateException.class, () -> command.execute(player, "fly", new String[0])));
		assertEquals(0, command.getCount().getOrDefault(NAME, 0));
		assertFalse(Cooldowner.inCooldown(cooldown, Cooldown.SYSTEM_COMMAND));
	}

	@Test
	void cooldownAndLimitApplyAcrossAliasesAndHaveIndependentBypasses() {
		when(player.hasPermission(NODE.getValue())).thenReturn(true);
		when(command.handler.execute(same(player), anyString(), any(String[].class))).thenReturn(true);
		assertTrue(command.execute(player, "speed", new String[0]));

		when(player.hasPermission(Permission.HLIB_BYPASS_LIMIT_COMMAND.getValue())).thenReturn(true);
		try (MockedStatic<Scheduler> scheduler = mockStatic(Scheduler.class)) {
			assertFalse(command.execute(player, "fly", new String[0]));
			scheduler.verify(() -> Scheduler.doAsync(any(Runnable.class)), never());
		}
		when(player.hasPermission(Permission.HLIB_BYPASS_LIMIT_COMMAND.getValue())).thenReturn(false);
		when(player.hasPermission(Permission.HLIB_BYPASS_COOLDOWN_COMMAND.getValue())).thenReturn(true);
		assertFalse(command.execute(player, "fly", new String[0]));
		assertEquals(1, command.getCount().get(NAME));

		Cooldowner.remove(cooldown, Cooldown.SYSTEM_COMMAND);
		when(player.hasPermission(Permission.HLIB_BYPASS_LIMIT_COMMAND.getValue())).thenReturn(true);
		assertTrue(command.execute(player, "fly", new String[0]));
		assertFalse(Cooldowner.inCooldown(cooldown, Cooldown.SYSTEM_COMMAND));
		verify(command.handler, times(2)).execute(same(player), anyString(), any(String[].class));
	}

	private static final class TestCommand extends HCommandBukkit {
		private final Command handler = mock(Command.class);

		private TestCommand(PermissionNode permission) {
			super(permission, "speed", Lists.newArrayList("Fly"), 300, 1);
		}

		@Override
		protected boolean run(CommandSender sender, String alias, String[] arguments) {
			return handler.execute(sender, alias, arguments);
		}

		@Override
		protected List<String> tab(CommandSender sender, String alias, String[] arguments) {
			return List.of();
		}
	}
}