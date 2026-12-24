package net.dehasher.hlib.hook;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.ExtraAnimationData;
import io.github.kosmx.emotes.api.events.server.ServerEmoteAPI;
import io.github.kosmx.emotes.common.CommonData;
import io.github.kosmx.emotes.server.network.AbstractServerEmotePlay;
import io.github.kosmx.emotes.server.serializer.UniversalEmoteSerializer;
import io.github.kosmx.emotes.server.services.InstanceService;
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Tools;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import static net.dehasher.hlib.data.Plugin.EMOTECRAFT;

public class EmoteCraftHook {
	public static void playEmote(final Player player, final Emotes emote) {
		playEmote(player, emote, true);
	}

	public static void playEmote(final Player player, final Emotes emote, final boolean force) {
		if (emote == null) return;
		final UUID uuid = getUUIDFromPlayer(player);
		if (uuid == null) return;
		final Animation animation = findEmote(emote.name());
		if (animation != null) ServerEmoteAPI.playEmote(uuid, animation, force);
	}

	public static void playEmote(final Player player, final Animation emote) {
		playEmote(player, emote, true);
	}

	public static void playEmote(final Player player, final Animation emote, final boolean force) {
		if (emote == null) return;
		final UUID uuid = getUUIDFromPlayer(player);
		if (uuid != null) ServerEmoteAPI.playEmote(uuid, emote, force);
	}

	public static boolean isEmotePlayed(final Player player) {
		final UUID uuid = getUUIDFromPlayer(player);
		return uuid != null && ServerEmoteAPI.getPlayedEmote(uuid) != null;
	}

	public static void stopEmote(final Player player) {
		final UUID uuid = getUUIDFromPlayer(player);
		if (uuid != null) ServerEmoteAPI.playEmote(uuid, null, false);
	}

	public static void reload() {
		reload(null);
	}

	public static void reload(@Nullable final Plugin plugin) {
		if (!isEnabled()) return;
		if (plugin != null) {
			final Path directory = InstanceService.INSTANCE.getExternalEmoteDir();
			Stream.of(Emotes.values()).forEach(emote -> copyEmote(plugin, directory, emote.name() + ".json"));
		}
		final Set<UUID> removed = UniversalEmoteSerializer.loadEmotes();
		if (removed.isEmpty()) return;
		final AbstractServerEmotePlay<?> server = AbstractServerEmotePlay.getInstance();
		server.updateClientEmotes(removed);
	}

	private static void copyEmote(final Plugin plugin, final Path directory, final String fileName) {
		// Тут незя юзать Tools.getFileSeparator() :(
		try (InputStream resource = plugin.getResource("emotes/" + fileName)) {
			if (resource == null) return;
			Files.createDirectories(directory);
			final Path temporary = Files.createTempFile(directory, fileName, ".tmp");
			try {
				Files.copy(resource, temporary, StandardCopyOption.REPLACE_EXISTING);
				try (InputStream input = Files.newInputStream(temporary)) {
					if (UniversalEmoteSerializer.readData(input, fileName).isEmpty()) throw new IOException("No animations found");
				}
				Files.move(temporary, directory.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
			} finally {
				Files.deleteIfExists(temporary);
			}
		} catch (IOException | RuntimeException exception) {
			Informer.send("Failed to load emote " + fileName + ": " + exception.getMessage());
		}
	}

	public static boolean isEmotecraftPlayer(final Player player) {
		if (player == null || !player.isOnline()) return false;
		return player.getListeningPluginChannels().contains(CommonData.MOD_ID + ":" + CommonData.playEmoteID);
	}

	@Nullable
	public static Animation getEmote(final String id) {
		if (id == null || id.isBlank() || !isEnabled()) return null;
		return findEmote(id);
	}

	@Nullable
	private static Animation findEmote(final String id) {
		return UniversalEmoteSerializer.getLoadedEmotes().values().stream()
				.filter(emote -> textToString(emote.data().getRaw(ExtraAnimationData.NAME_KEY)).equalsIgnoreCase(id))
				.findFirst().orElse(null);
	}

	private static String textToString(final Object text) {
		try {
			if (text instanceof JsonElement json) return fromJson(json);
			if (!(text instanceof String value)) return "";
			final String stripped = value.stripLeading();
			if (!stripped.startsWith("{") && !stripped.startsWith("[") && !stripped.startsWith("\"")) return value;
			return fromJson(JsonParser.parseString(stripped));
		} catch (RuntimeException ignored) {
			return text instanceof String value ? value : "";
		}
	}

	private static String fromJson(final JsonElement element) {
		if (element.isJsonArray()) {
			List<String> names = element.getAsJsonArray().asList().stream()
					.map(entry -> Color.plain(GsonComponentSerializer.gson().deserializeFromTree(entry)))
					.toList();
			return Tools.join("-", names);
		}
		return Color.plain(GsonComponentSerializer.gson().deserializeFromTree(element));
	}

	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	private static boolean isEnabled() {
		return Bukkit.getPluginManager().isPluginEnabled(EMOTECRAFT.getName());
	}

	// Миллиардная попытка исправить NPE от Player'a...
	@Nullable
	private static UUID getUUIDFromPlayer(final Player player) {
		if (player == null || !player.isOnline() || !isEnabled()) return null;
		return player.getUniqueId();
	}

	public enum Emotes {
		PISS, KISS, CRY, VOMIT, RF, RV
	}
}