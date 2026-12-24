package net.dehasher.hlib.hook;

import com.google.gson.JsonParser;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.ExtraAnimationData;
import io.github.kosmx.emotes.api.events.server.ServerEmoteAPI;
import io.github.kosmx.emotes.server.config.CommonConfig;
import io.github.kosmx.emotes.server.config.Serializer;
import io.github.kosmx.emotes.server.network.AbstractServerEmotePlay;
import io.github.kosmx.emotes.server.serializer.UniversalEmoteSerializer;
import it.unimi.dsi.fastutil.Pair;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.OfflineTest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.redlance.common.services.ServiceUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmoteCraftHookTest implements OfflineTest {
	private static final String KISS = "{\"name\":\"KISS\",\"emote\":{\"beginTick\":0,\"endTick\":5,\"stopTick\":6,\"moves\":[{\"tick\":1,\"head\":{\"y\":1}}]}}";
	@TempDir
	private Path directory;
	@AutoClose
	private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
	private final PluginManager manager = mock(PluginManager.class);
	private final Plugin plugin = mock(Plugin.class);
	private final Player player = mock(Player.class);
	@SuppressWarnings("rawtypes")
	@AutoClose
	private final MockedStatic<Serializer> serializer = mockStatic(Serializer.class);
	private Map<UUID, Animation> visible;
	private Map<UUID, Animation> hidden;

	@BeforeEach
	void setUp() {
		bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
		when(manager.isPluginEnabled("emotecraft")).thenReturn(true);
		when(player.isOnline()).thenReturn(true);
		when(player.getUniqueId()).thenReturn(UUID.randomUUID());
		CommonConfig config = new CommonConfig();
		config.loadBuiltinEmotes.set(false);
		config.emotesDir.set(directory.resolve("custom").toString());
		serializer.when(Serializer::getConfig).thenReturn(config);
		visible = Map.copyOf(UniversalEmoteSerializer.SERVER_EMOTES);
		hidden = Map.copyOf(UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES);
		UniversalEmoteSerializer.SERVER_EMOTES.clear();
		UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES.clear();
	}

	@AfterEach
	void restore() {
		UniversalEmoteSerializer.SERVER_EMOTES.clear();
		UniversalEmoteSerializer.SERVER_EMOTES.putAll(visible);
		UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES.clear();
		UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES.putAll(hidden);
	}

	@Test
	void reloadPreservesMissingAndInvalidResourcesAndRefreshesTheLookup() throws IOException {
		final Path file = directory.resolve("custom/KISS.json");
		when(plugin.getResource("emotes/KISS.json")).thenReturn(
				new ByteArrayInputStream(KISS.getBytes(StandardCharsets.UTF_8)),
				null,
				new ByteArrayInputStream("{".getBytes(StandardCharsets.UTF_8)));
		assertNull(EmoteCraftHook.getEmote("KISS"));
		EmoteCraftHook.reload(plugin);
		assertEquals(KISS, Files.readString(file));
		Animation first = EmoteCraftHook.getEmote("kiss");
		assertNotNull(first);
		assertSame(first, UniversalEmoteSerializer.SERVER_EMOTES.get(first.uuid()));

		EmoteCraftHook.reload(plugin);
		assertEquals(KISS, Files.readString(file));
		assertNotSame(first, EmoteCraftHook.getEmote("KISS"));
		try (MockedStatic<Informer> messages = mockStatic(Informer.class)) {
			EmoteCraftHook.reload(plugin);
			messages.verify(() -> Informer.send(contains("KISS.json")));
		}
		assertEquals(KISS, Files.readString(file));
		assertNotNull(EmoteCraftHook.getEmote("KISS"));
	}

	@SuppressWarnings("rawtypes")
	@Test
	void reloadNotifiesClientsAboutRemovedEmotes() throws IOException {
		when(plugin.getResource("emotes/KISS.json")).thenReturn(new ByteArrayInputStream(KISS.getBytes(StandardCharsets.UTF_8)));
		EmoteCraftHook.reload(plugin);
		final Animation emote = EmoteCraftHook.getEmote("KISS");
		assertNotNull(emote);
		Files.delete(directory.resolve("custom/KISS.json"));
		try (MockedStatic<ServiceUtils> _ = mockStatic(ServiceUtils.class); MockedStatic<AbstractServerEmotePlay> network = mockStatic(AbstractServerEmotePlay.class)) {
			AbstractServerEmotePlay<?> server = mock(AbstractServerEmotePlay.class);
			network.when(AbstractServerEmotePlay::getInstance).thenReturn(server);
			EmoteCraftHook.reload();
			verify(server).updateClientEmotes(Set.of(emote.uuid()));
			assertNull(EmoteCraftHook.getEmote("KISS"));
		}
	}

	@Test
	void looksUpHiddenEmotesByFormattedNameAndHandlesRemoval() {
		Serializer.getConfig().loadEmotesServerSide.set(false);
		when(plugin.getResource("emotes/KISS.json")).thenReturn(new ByteArrayInputStream(KISS.getBytes(StandardCharsets.UTF_8)));
		EmoteCraftHook.reload(plugin);
		Animation emote = EmoteCraftHook.getEmote("kiss");
		assertNotNull(emote);
		assertSame(emote, UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES.get(emote.uuid()));
		emote.data().put(ExtraAnimationData.NAME_KEY, JsonParser.parseString("{\"text\":\"Hello\",\"color\":\"blue\"}"));
		assertSame(emote, EmoteCraftHook.getEmote("HELLO"));
		emote.data().put(ExtraAnimationData.NAME_KEY, "[\"Hello\",{\"text\":\"world\"}]");
		assertSame(emote, EmoteCraftHook.getEmote("hello-world"));
		UniversalEmoteSerializer.HIDDEN_SERVER_EMOTES.clear();
		assertNull(EmoteCraftHook.getEmote("hello-world"));
	}

	@Test
	void playsWithRequestedForceAndStopsOnlyOnExplicitRequest() {
		when(plugin.getResource("emotes/KISS.json")).thenReturn(new ByteArrayInputStream(KISS.getBytes(StandardCharsets.UTF_8)));
		EmoteCraftHook.reload(plugin);
		final Animation emote = EmoteCraftHook.getEmote("KISS");
		assertNotNull(emote);
		final UUID uuid = player.getUniqueId();
		try (MockedStatic<ServiceUtils> _ = mockStatic(ServiceUtils.class); MockedStatic<ServerEmoteAPI> api = mockStatic(ServerEmoteAPI.class)) {
			EmoteCraftHook.playEmote(player, EmoteCraftHook.Emotes.CRY);
			EmoteCraftHook.playEmote(player, (Animation) null);
			api.verifyNoInteractions();
			EmoteCraftHook.playEmote(player, EmoteCraftHook.Emotes.KISS);
			EmoteCraftHook.playEmote(player, emote, false);
			api.verify(() -> ServerEmoteAPI.playEmote(uuid, emote, true));
			api.verify(() -> ServerEmoteAPI.playEmote(uuid, emote, false));
			assertFalse(EmoteCraftHook.isEmotePlayed(player));
			api.when(() -> ServerEmoteAPI.getPlayedEmote(uuid)).thenReturn(Pair.of(emote, 1F));
			assertTrue(EmoteCraftHook.isEmotePlayed(player));
			EmoteCraftHook.stopEmote(player);
			api.verify(() -> ServerEmoteAPI.playEmote(uuid, null, false));
		}
	}

	@Test
	void checksTheChannelAndSkipsOfflinePlayersAndDisabledPlugin() {
		assertFalse(EmoteCraftHook.isEmotecraftPlayer(null));
		assertFalse(EmoteCraftHook.isEmotecraftPlayer(player));
		when(player.getListeningPluginChannels()).thenReturn(Set.of("emotecraft:emote"));
		assertTrue(EmoteCraftHook.isEmotecraftPlayer(player));
		when(player.isOnline()).thenReturn(false);
		assertFalse(EmoteCraftHook.isEmotecraftPlayer(player));
		assertFalse(EmoteCraftHook.isEmotePlayed(player));
		EmoteCraftHook.stopEmote(player);
		when(player.isOnline()).thenReturn(true);
		when(manager.isPluginEnabled("emotecraft")).thenReturn(false);
		assertFalse(EmoteCraftHook.isEmotePlayed(player));
		EmoteCraftHook.reload(plugin);
		verifyNoInteractions(plugin);
	}
}