package net.dehasher.hlib.file;

import net.dehasher.hlib.file.configuration.ConfigurationSection;
import net.dehasher.hlib.file.configuration.InvalidConfigurationException;
import net.dehasher.hlib.file.configuration.file.YamlConfiguration;
import net.dehasher.hlib.file.configuration.serialization.ConfigurationSerializable;
import net.dehasher.hlib.file.configuration.serialization.ConfigurationSerialization;
import net.dehasher.hlib.file.configuration.serialization.SerializableAs;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class YamlConfigurationTest {
	@ParameterizedTest
	@ValueSource(strings = {
			"scalar",
			"[1, 2]",
			"list: [",
			"point: {\"==\": missing-alias}",
			"point: {\"==\": missing-alias, null: true}",
			"null: value",
			"settings: {\"\": value}"
	})
	void invalidInputClosesReaderAndReportsConfigurationError(String input) {
		YamlConfiguration yaml = new YamlConfiguration();
		StringReader reader = new StringReader(input);

		assertThrows(InvalidConfigurationException.class, () -> yaml.load(reader));
		assertThrows(IOException.class, reader::read);
	}

	@Test
	void customSeparatorPreservesDottedKeysAndRelativePaths() throws InvalidConfigurationException {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.options().pathSeparator('/');
		yaml.loadFromString("users: {alex.dev: {group: vip, score: 50}}");

		assertEquals("vip", yaml.getString("users/alex.dev/group"));
		assertEquals(List.of("users"), List.copyOf(yaml.getKeys(false)));
		assertEquals(List.of("users", "users/alex.dev", "users/alex.dev/group", "users/alex.dev/score"), List.copyOf(yaml.getKeys(true)));
		ConfigurationSection user = yaml.getConfigurationSection("users/alex.dev");
		assertNotNull(user);
		assertEquals("users/alex.dev", user.getCurrentPath());
		assertEquals(Map.of("group", "vip", "score", 50), user.getValues(true));

		user.set("score", null);
		YamlConfiguration copy = new YamlConfiguration();
		copy.options().pathSeparator('/');
		copy.loadFromString(yaml.saveToString());
		assertEquals("vip", copy.getString("users/alex.dev/group"));
		assertFalse(copy.contains("users/alex.dev/score"));
	}

	@Test
	void nestedDefaultsAreOnlyPersistedWhenCopyIsEnabled() throws InvalidConfigurationException {
		YamlConfiguration yaml = new YamlConfiguration();
		yaml.addDefault("menu.rows", 4);
		yaml.addDefault("menu.enabled", true);
		yaml.set("menu.rows", 6);
		assertEquals(6, yaml.getInt("menu.rows"));
		assertTrue(yaml.getBoolean("menu.enabled"));
		assertFalse(yaml.contains("menu.enabled", true));
		assertFalse(yaml.isSet("menu.enabled"));

		YamlConfiguration explicit = new YamlConfiguration();
		explicit.loadFromString(yaml.saveToString());
		assertEquals(6, explicit.getInt("menu.rows"));
		assertFalse(explicit.contains("menu.enabled"));

		yaml.options().copyDefaults(true);
		YamlConfiguration merged = new YamlConfiguration();
		merged.loadFromString(yaml.saveToString());
		assertEquals(6, merged.getInt("menu.rows"));
		assertTrue(merged.getBoolean("menu.enabled"));

		yaml.set("menu.rows", null);
		assertEquals(4, yaml.getInt("menu.rows"));
		assertFalse(yaml.contains("menu.rows", true));
	}

	@Test
	void registeredAliasesRoundTripInSectionsAndLists() throws InvalidConfigurationException {
		ConfigurationSerialization.registerClass(Point.class);
		try {
			YamlConfiguration yaml = new YamlConfiguration();
			yaml.loadFromString("world: {spawn: {\"==\": test-point, x: -7, z: 12}}");
			Point spawn = new Point(-7, 12);
			assertEquals(spawn, yaml.getSerializable("world.spawn", Point.class));
			List<Point> route = List.of(spawn, new Point(0, -8));
			yaml.set("world.route", route);

			String saved = yaml.saveToString();
			assertTrue(saved.contains("test-point"));
			YamlConfiguration copy = new YamlConfiguration();
			copy.loadFromString(saved);
			assertEquals(spawn, copy.getSerializable("world.spawn", Point.class));
			assertEquals(route, copy.getList("world.route"));
		} finally {
			ConfigurationSerialization.unregisterClass(Point.class);
		}
	}

	@SerializableAs("test-point")
	public record Point(int x, int z) implements ConfigurationSerializable {
		public Point(Map<String, Object> values) {
			this((int) values.get("x"), (int) values.get("z"));
		}

		@Override
		public @NonNull Map<String, Object> serialize() {
			return Map.of("x", x(), "z", z());
		}
	}
}