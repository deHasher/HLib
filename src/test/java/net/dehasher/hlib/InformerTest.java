package net.dehasher.hlib;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import net.dehasher.hlib.config.Info;
import net.dehasher.hlib.data.Platform;
import net.dehasher.hlib.platform.velocity.HLib;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static net.dehasher.hlib.OfflineTest.whenStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InformerTest implements OfflineTest {
	@AutoClose
	private final MockedStatic<Platform> platform = mockStatic(Platform.class, CALLS_REAL_METHODS);
	@AutoClose
	private final MockedStatic<HLib> library = mockStatic(HLib.class);
	private final Player player = mock(Player.class);
	private final ServerConnection server = mock(ServerConnection.class);
	private final MinecraftChannelIdentifier channel = MinecraftChannelIdentifier.from(Informer.CHANNEL);

	@BeforeEach
	void connect() {
		platform.when(Platform::get).thenReturn(Platform.VELOCITY);
		whenStatic(library, HLib::getChannelIdentifier).thenReturn(channel);
		when(player.isActive()).thenReturn(true);
		when(player.getCurrentServer()).thenReturn(Optional.of(server));
		when(server.sendPluginMessage(eq(channel), any(byte[].class))).thenReturn(true);
	}

	private byte[] packet() {
		ArgumentCaptor<byte[]> payload = ArgumentCaptor.forClass(byte[].class);
		verify(server).sendPluginMessage(eq(channel), payload.capture());
		return payload.getValue();
	}

	@Test
	void forwardsTemplateWithLiteralComponentsAndProxyGlobalsForBackendRendering() throws IOException {
		Component name = Component.text("<red>Алекс", NamedTextColor.AQUA);
		Color.Template template = new Color.Template("<prefix><name> <papi:player_name>", Map.of("name", name));
		Informer.send(player, template);

		assertEquals("hlib:main", channel.getId());
		try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(packet()))) {
			assertEquals("message", input.readUTF());
			assertEquals(template.text(), input.readUTF());
			Color.Template received = Color.Template.decode(template.text(), input.readUTF());
			assertEquals(template.bindings(), received.bindings());
			assertEquals(Map.of("prefix", Info.Placeholders.prefix, "site_url", Info.Placeholders.site_url), received.globals());
			assertEquals(-1, input.read());
		}
		verify(player, never()).sendMessage(any(Component.class));
	}

	@Test
	void countsModifiedUtfBytesIncludingFieldHeadersAndFallsBackOneByteOverLimit() throws IOException {
		int textBytes = 32_766 - 2 * Short.BYTES - "message".length();
		String fits = "🗝".repeat(textBytes / 6) + "!".repeat(textBytes % 6);
		Informer.send(player, fits);
		verify(player, never()).sendMessage(any(Component.class));
		Informer.send(player, fits + "!");

		byte[] payload = packet();
		assertEquals(32_766, payload.length);
		try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(payload))) {
			assertEquals("message", input.readUTF());
			assertEquals(fits, input.readUTF());
			assertEquals(-1, input.read());
		}
		ArgumentCaptor<Component> direct = ArgumentCaptor.forClass(Component.class);
		verify(player).sendMessage(direct.capture());
		assertEquals(fits + "!", Color.plain(direct.getValue()));
	}

	@Test
	void fallsBackExactlyOnceForMissingRejectedAndClosedConnections() {
		when(player.getCurrentServer()).thenReturn(Optional.empty()).thenReturn(Optional.of(server));
		when(server.sendPluginMessage(eq(channel), any(byte[].class))).thenReturn(false).thenThrow(new IllegalStateException("closed"));

		Informer.send(player, "<red>Нет сервера");
		Informer.send(player, new Color.Template("<name>", Map.of("name", Component.text("<gold>Алекс"))));
		Informer.send(player, "<green>Отключён");

		verify(server, times(2)).sendPluginMessage(eq(channel), any(byte[].class));
		ArgumentCaptor<Component> direct = ArgumentCaptor.forClass(Component.class);
		verify(player, times(3)).sendMessage(direct.capture());
		assertEquals(List.of("Нет сервера", "<gold>Алекс", "Отключён"), direct.getAllValues().stream().map(Color::plain).toList());
	}

	@Test
	void sendsAnAlreadyRenderedComponentDirectly() {
		Component rendered = Component.text("<prefix>", NamedTextColor.GOLD);
		Informer.send(player, rendered);
		verify(player).sendMessage(same(rendered));
		verifyNoInteractions(server);
	}
}