package net.dehasher.hlib.api.command;

import com.google.common.collect.Lists;
import net.dehasher.hlib.api.command.HCommandPreflight.Prepared;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import java.util.List;
import static net.dehasher.hlib.api.command.HCommandPreflight.Result.ALLOWED;
import static net.dehasher.hlib.api.command.HCommandPreflight.Result.DENIED;
import static net.dehasher.hlib.api.command.HCommandPreflight.Result.UNAVAILABLE;
import static net.dehasher.hlib.api.command.HCommandPreflight.prepare;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HCommandPreflightTest {
	private final CommandSender sender = mock(CommandSender.class);
	private final CommandMap registry = mock(CommandMap.class);

	@AutoClose
	private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);

	@BeforeEach
	void setUp() {
		bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
		bukkit.when(Bukkit::getCommandMap).thenReturn(registry);
	}

	@Test
	void repeatedChecksUseOriginalLabelsAndFreshArgumentsWithoutExecutingCommands() {
		HCommandBukkit command = mock(HCommandBukkit.class);
		Command external = mock(Command.class);
		when(registry.getCommand("shop:give")).thenReturn(command);
		when(registry.getCommand("/set")).thenReturn(external);
		when(command.canExecute(same(sender), eq("shop:give"), any(String[].class))).thenAnswer(call -> {
			String[] arguments = call.getArgument(2);
			assertArrayEquals(new String[]{"Alex", "", "Rare_Key"}, arguments);
			arguments[0] = "changed";
			return true;
		});
		List<String> lines = Lists.newArrayList("   /SHOP:Give Alex  Rare_Key  ", "//set stone");
		Prepared prepared = prepare(sender, lines);
		lines.clear();
		verifyNoInteractions(command, external);

		assertEquals(ALLOWED, prepared.check());
		assertEquals(ALLOWED, prepared.check());
		verify(command, times(2)).canExecute(same(sender), eq("shop:give"), any(String[].class));
		verifyNoMoreInteractions(command);
		verifyNoInteractions(external, sender);
	}

	@Test
	void domainChecksAreRepeatedInOrderAndStopAtTheFirstDenial() {
		HCommandBukkit command = mock(HCommandBukkit.class);
		when(registry.getCommand("give")).thenReturn(command);
		when(command.canExecute(sender, "give", new String[]{"first"})).thenReturn(true, false);
		when(command.canExecute(sender, "give", new String[]{"second"})).thenReturn(true);
		Prepared prepared = prepare(sender, List.of("give first", "give second"));

		assertEquals(ALLOWED, prepared.check());
		assertEquals(DENIED, prepared.check());
		verify(command, times(2)).canExecute(sender, "give", new String[]{"first"});
		verify(command).canExecute(sender, "give", new String[]{"second"});
		verifyNoMoreInteractions(command);
	}

	@Test
	void disabledOwnerOrReplacementInvalidatesTheEntireBatchBeforeDomainChecks() {
		HCommandBukkit first = mock(HCommandBukkit.class);
		PluginCommand last = mock(PluginCommand.class);
		Plugin owner = mock(Plugin.class);
		when(first.canExecute(sender, "claim", new String[0])).thenReturn(true);
		when(last.getPlugin()).thenReturn(owner);
		when(owner.isEnabled()).thenReturn(true);
		when(registry.getCommand("claim")).thenReturn(first);
		when(registry.getCommand("reward")).thenReturn(last);
		Prepared prepared = prepare(sender, List.of("claim", "reward"));
		assertEquals(ALLOWED, prepared.check());

		when(owner.isEnabled()).thenReturn(false);
		assertEquals(UNAVAILABLE, prepared.check());
		when(owner.isEnabled()).thenReturn(true);
		Command replacement = mock(Command.class);
		when(registry.getCommand("reward")).thenReturn(replacement);
		assertEquals(UNAVAILABLE, prepared.check());
		verify(first).canExecute(sender, "claim", new String[0]);
		verifyNoMoreInteractions(first);
		verifyNoInteractions(replacement);
	}

	@Test
	void emptyOrUnresolvedCommandsCannotBecomeValidByLateRegistration() {
		assertEquals(UNAVAILABLE, prepare(sender, List.of()).check());
		assertEquals(UNAVAILABLE, prepare(sender, List.of("   ")).check());
		assertEquals(UNAVAILABLE, prepare(sender, List.of("/")).check());
		Prepared unresolved = prepare(sender, List.of("late"));
		Command command = mock(Command.class);
		when(registry.getCommand("late")).thenReturn(command);
		assertEquals(UNAVAILABLE, unresolved.check());
		assertEquals(ALLOWED, prepare(sender, List.of("late")).check());
	}

	@Test
	void propagatesDomainFailureToTheCaller() {
		HCommandBukkit command = mock(HCommandBukkit.class);
		when(registry.getCommand("claim")).thenReturn(command);
		IllegalStateException failure = new IllegalStateException("reward unavailable");
		when(command.canExecute(sender, "claim", new String[0])).thenThrow(failure);
		Prepared prepared = prepare(sender, List.of("claim"));

		assertSame(failure, assertThrows(IllegalStateException.class, prepared::check));
	}

	@Test
	void refusesBothPhasesOffTheMainThread() {
		Prepared prepared = prepare(sender, List.of("give Alex"));
		bukkit.when(Bukkit::isPrimaryThread).thenReturn(false);

		assertThrows(IllegalStateException.class, () -> prepare(sender, List.of("give Alex")));
		assertThrows(IllegalStateException.class, prepared::check);
		verify(registry).getCommand("give");
	}
}