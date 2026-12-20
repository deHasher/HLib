package net.dehasher.hlib.file;

import net.dehasher.hlib.Informer;
import net.dehasher.hlib.OfflineTest;
import net.dehasher.hlib.Tools;
import net.dehasher.hlib.file.provider.StandaloneConfigurationProvider;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PluginConfigurationTest implements OfflineTest {
	@AutoClose
	private final MockedStatic<Informer> informer = mockStatic(Informer.class);
	private final PluginCfg plugin = mock(PluginCfg.class);

	@TempDir
	Path directory;

	private Settings setup(Path path) {
		when(plugin.getFile()).thenReturn("menu.yml");
		Settings settings = Configuration.builder(Settings.class).provider(StandaloneConfigurationProvider.class).file(path).build();
		Tools.setupConfigFile(plugin, settings);
		return settings;
	}

	@ParameterizedTest
	@ValueSource(strings = {"rows: [", "nested: {null: true}", "nested: {\"\": true}"})
	void unreadableConfigurationIsNeverReplacedWithDefaults(String input) throws IOException {
		Path file = Files.writeString(directory.resolve("menu.yml"), input);
		Settings settings = setup(file);

		assertFalse(settings.getConfigurationProvider().isFileSuccessfullyLoaded());
		verify(plugin, never()).reload(any());
		assertEquals(input, Files.readString(file));
		try (Stream<Path> entries = Files.list(directory)) {
			assertEquals(List.of(file), entries.toList());
		}
	}

	@Test
	void failedInitialSaveCannotTriggerMigrationWithAnEmptyConfiguration() throws IOException {
		Path parent = Files.writeString(directory.resolve("blocked"), "existing");
		Settings settings = setup(parent.resolve("menu.yml"));
		assertFalse(settings.getConfigurationProvider().isFileSuccessfullyLoaded());
		assertEquals("existing", Files.readString(parent));
		verify(plugin, never()).reload(any());
		informer.verify(() -> Informer.send("Failed to create and load menu.yml"));
	}

	@Test
	void failedBackupPreservesFileAndInMemorySettingsAndSkipsMigration() throws IOException {
		Path file = Files.writeString(directory.resolve("menu.yml"), "rows: 6\n");
		Settings settings = Configuration.builder(Settings.class).provider(StandaloneConfigurationProvider.class).file(file).build();
		settings.version = "3";
		settings.rows = 4;
		when(plugin.getFile()).thenReturn("missing/menu.yml");

		Tools.setupConfigFile(plugin, settings);

		assertEquals("rows: 6\n", Files.readString(file));
		assertEquals("3", settings.version);
		assertEquals(4, settings.rows);
		verify(plugin, never()).reload(any());
	}

	@Test
	void readableFileWithoutVersionIsBackedUpBeforeLoadingDefaults() throws IOException {
		String previous = "rows: 6\n";
		Path file = Files.writeString(directory.resolve("menu.yml"), previous);
		Settings settings = setup(file);

		try (Stream<Path> entries = Files.list(directory)) {
			List<Path> backups = entries.filter(entry -> directory.relativize(entry).toString().startsWith("menu.yml.old.")).toList();
			assertEquals(1, backups.size());
			assertEquals(previous, Files.readString(backups.getFirst()));
		}
		assertEquals("2", settings.getYamlConfiguration().getString("version"));
		assertEquals(3, settings.getYamlConfiguration().getInt("rows"));
		verify(plugin).reload(settings.getConfigurationProvider());
	}

	@Test
	void existingVersionAndValuesAreAvailableToMigrationWithoutRewritingTheFile() throws IOException {
		String previous = "version: \"1\"\nrows: 6\n";
		Path file = Files.writeString(directory.resolve("menu.yml"), previous);
		Settings settings = setup(file);

		assertEquals("2", settings.version);
		assertEquals(6, settings.rows);
		assertEquals("1", settings.getYamlConfiguration().getString("version"));
		assertEquals(previous, Files.readString(file));
		verify(plugin).reload(settings.getConfigurationProvider());
	}

	static final class Settings extends Configuration {
		@Annotations.Final
		String version = "2";
		int rows = 3;
	}
}