package net.dehasher.hlib.file;

import net.dehasher.hlib.file.configuration.InvalidConfigurationException;
import net.dehasher.hlib.file.configuration.file.YamlConfiguration;
import net.dehasher.hlib.file.configuration.serialization.ConfigurationSerializable;
import net.dehasher.hlib.file.configuration.serialization.ConfigurationSerialization;
import net.dehasher.hlib.file.configuration.serialization.SerializableAs;
import net.dehasher.hlib.file.provider.StandaloneConfigurationProvider;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
	@Test
	void saveDoesNotReuseAnotherWritersTemporaryFile(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("settings.yml");
		Path other = directory.resolve("___tmpconfig");
		String unfinished = "#".repeat(512) + "\nstale: leaked\n";
		Files.writeString(other, unfinished);

		Settings settings = build(Settings.class, file);
		assertFalse(settings.load());
		settings.save();

		assertTrue(settings.load());
		assertFalse(settings.getYamlConfiguration().contains("stale"));
		assertEquals(unfinished, Files.readString(other));
	}

	@Test
	void failedReplacementLeavesDestinationIntactAndRemovesTemporaryFile(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("settings.yml");
		Settings settings = build(Settings.class, file);
		assertFalse(settings.load());
		Path marker = Files.createDirectory(file).resolve("existing");
		Files.writeString(marker, "данные");

		settings.save();

		assertEquals("данные", Files.readString(marker));
		try (Stream<Path> entries = Files.list(directory)) {
			assertEquals(List.of(file), entries.toList());
		}
	}

	@Test
	void saveBeforeLoadCreatesParentDirectoriesAndWritesAnnotatedDefaults(@TempDir Path directory) throws IOException, InvalidConfigurationException {
		Path file = directory.resolve("nested/settings.yml");
		Settings settings = build(Settings.class, file);
		assertFalse(Files.exists(file));

		settings.save();

		assertTrue(Files.readString(file).startsWith("# Настройки игрока"));
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.load(file.toFile());
		assertEquals(Map.of("schema", "2", "display-name", "<green>Игрок <player></green>", "rows", 4, "mode", "AUTO"), yaml.getValues(false));
	}

	@Test
	void builderRegistersAliasesWithoutReadingTheFile(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("profile.yml");
		Files.writeString(file, "badge: {\"==\": test-badge, name: vip}\n");
		CountingProvider provider = new CountingProvider();
		try {
			Profile profile = Configuration.builder(Profile.class)
					.provider(provider)
					.file(file)
					.addSerializable(Badge.class)
					.build();

			assertEquals(0, provider.reloads);
			assertFalse(provider.isFileSuccessfullyLoaded());
			assertEquals(Badge.class, ConfigurationSerialization.getClassByAlias("test-badge"));
			assertTrue(profile.load());
			assertEquals(1, provider.reloads);
			assertEquals(new Badge("vip"), profile.badge);
		} finally {
			ConfigurationSerialization.unregisterClass(Badge.class);
		}
	}

	@Test
	void primitiveAndReferenceArraysRoundTripAndAcceptEmptyLists(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("slots.yml");
		Files.writeString(file, "labels: [Первый, \"42\", Последний]\nslots: [0, 7, 53]\n");
		Layout layout = build(Layout.class, file);
		assertTrue(layout.load());
		assertArrayEquals(new String[]{"Первый", "42", "Последний"}, layout.labels);
		assertArrayEquals(new int[]{0, 7, 53}, layout.slots);

		layout.save();
		Layout copy = build(Layout.class, file);
		assertTrue(copy.load());
		assertArrayEquals(layout.labels, copy.labels);
		assertArrayEquals(layout.slots, copy.slots);

		Files.writeString(file, "labels: []\nslots: []\n");
		assertTrue(copy.load());
		assertArrayEquals(new String[0], copy.labels);
		assertArrayEquals(new int[0], copy.slots);
	}

	@Test
	void incompatibleElementsDoNotPartiallyReplaceArrays(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("slots.yml");
		Layout layout = build(Layout.class, file);
		String[] labels = layout.labels;
		int[] slots = layout.slots;
		Files.writeString(file, "labels: [start, 7]\nslots: [2, null]\n");

		assertTrue(layout.load());
		assertSame(labels, layout.labels);
		assertSame(slots, layout.slots);
		assertArrayEquals(new String[]{"left", "right"}, layout.labels);
		assertArrayEquals(new int[]{1, 3}, layout.slots);
	}

	@Test
	void reloadPreservesFieldsWithInvalidValuesAndStillUpdatesValidOnes(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("settings.yml");
		Settings settings = build(Settings.class, file);
		Files.writeString(file, """
				schema: "1"
				runtime: override
				display-name: "<gold>Гость</gold>"
				rows: 6
				mode: manual
				unknown: 42
				""");
		assertTrue(settings.load());
		assertEquals("2", settings.version);
		assertEquals("local", settings.runtime);
		assertEquals("<gold>Гость</gold>", settings.displayName);
		assertEquals(6, settings.rows);
		assertEquals(Mode.MANUAL, settings.mode);
		assertTrue(settings.getYamlConfiguration().contains("unknown"));

		Files.writeString(file, """
				rows: many
				mode: missing
				display-name: "<blue>Участник</blue>"
				""");
		assertTrue(settings.load());
		assertEquals(6, settings.rows);
		assertEquals(Mode.MANUAL, settings.mode);
		assertEquals("<blue>Участник</blue>", settings.displayName);
		assertFalse(settings.getYamlConfiguration().contains("unknown"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"display-name: [", "users: {null: true}", "settings: {\"\": value}"})
	void malformedYamlDoesNotPartiallyUpdateFieldsOrOverwriteTheFile(String invalid, @TempDir Path directory) throws IOException {
		Path file = directory.resolve("settings.yml");
		Settings settings = build(Settings.class, file);
		Files.writeString(file, "rows: 5\nmode: MANUAL\ndisplay-name: Первый\n");
		assertTrue(settings.load());

		String malformed = "rows: 1\nmode: AUTO\n" + invalid + "\n";
		Files.writeString(file, malformed);
		assertFalse(settings.load());
		assertEquals(malformed, Files.readString(file));
		assertFalse(settings.getYamlConfiguration().contains("rows"));
		assertEquals(5, settings.rows);
		assertEquals(Mode.MANUAL, settings.mode);
		assertEquals("Первый", settings.displayName);

		Files.writeString(file, "rows: 3\nmode: AUTO\ndisplay-name: Второй\n");
		assertTrue(settings.load());
		assertEquals(3, settings.rows);
		assertEquals(Mode.AUTO, settings.mode);
		assertEquals("Второй", settings.displayName);
	}

	@Test
	void nestedMapsAndListsKeepTheirShapeAndOrderAcrossRepeatedSaves(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("rewards.yml");
		Files.writeString(file, """
				rewards:
				  reward-commands:
				    premium:
				      "10": ["give <player> stone", "warp <player>"]
				      "2": ["announce"]
				    guest:
				      "1": []
				    other: {}
				  rules:
				    - {name: lobby, actions: [warp], active: true}
				    - {name: custom, price: {coins: 5}}
				""");

		Rewards rewards = readRewards(file);
		rewards.save();
		Rewards saved = readRewards(file);
		saved.save();
		readRewards(file);
	}

	private static Rewards readRewards(Path file) {
		Rewards model = build(Rewards.class, file);
		assertTrue(model.load());
		Map<String, Map<String, List<String>>> commands = model.rewards.commands;
		List<String> actions = List.of("give <player> stone", "warp <player>");
		assertEquals(List.of("premium", "guest", "other"), List.copyOf(commands.keySet()));
		assertEquals(List.of("10", "2"), List.copyOf(commands.get("premium").keySet()));
		assertEquals(Map.of("10", actions, "2", List.of("announce")), commands.get("premium"));
		assertEquals(Map.of("1", List.of()), commands.get("guest"));
		assertEquals(Map.of(), commands.get("other"));
		assertEquals(List.of(
				Map.of("name", "lobby", "actions", List.of("warp"), "active", true),
				Map.of("name", "custom", "price", Map.of("coins", 5))
		), model.rewards.rules);

		YamlConfiguration yaml = model.getYamlConfiguration();
		assertTrue(yaml.isConfigurationSection("rewards.reward-commands.premium"));
		assertEquals(actions, yaml.getValues(true).get("rewards.reward-commands.premium.10"));
		return model;
	}

	private static <T extends Configuration> T build(Class<T> type, Path file) {
		return Configuration.builder(type)
				.provider(StandaloneConfigurationProvider.class)
				.file(file)
				.build();
	}

	static final class CountingProvider extends StandaloneConfigurationProvider {
		int reloads;

		@Override
		public void reloadFileFromDisk() {
			reloads++;
			super.reloadFileFromDisk();
		}
	}

	static final class Profile extends Configuration {
		Badge badge = new Badge("default");
	}

	@SerializableAs("test-badge")
	public record Badge(String name) implements ConfigurationSerializable {
		public static Badge deserialize(Map<String, Object> values) {
			return new Badge((String) values.get("name"));
		}

		@Override
		public @NonNull Map<String, Object> serialize() {
			return Map.of("name", name());
		}
	}

	static final class Layout extends Configuration {
		String[] labels = {"left", "right"};
		int[] slots = {1, 3};
	}

	static final class Rewards extends Configuration {
		RewardSection rewards = new RewardSection();
	}

	static final class RewardSection implements ConfigurationSection {
		@Annotations.Key("reward-commands")
		Map<String, Map<String, List<String>>> commands = Map.of();
		List<Map<String, Object>> rules = List.of();
	}

	@Annotations.Comment("Настройки игрока")
	static final class Settings extends Configuration {
		@Annotations.Final
		@Annotations.Key("schema")
		String version = "2";

		@Annotations.Ignore
		String runtime = "local";

		@Annotations.Key("display-name")
		String displayName = "<green>Игрок <player></green>";

		int rows = 4;
		Mode mode = Mode.AUTO;
	}

	enum Mode {
		AUTO, MANUAL
	}
}