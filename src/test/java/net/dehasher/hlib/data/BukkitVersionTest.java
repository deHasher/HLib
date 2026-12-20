package net.dehasher.hlib.data;

import net.dehasher.hlib.OfflineTest;
import net.dehasher.hlib.Tools;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import static net.dehasher.hlib.data.BukkitVersion.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BukkitVersionTest implements OfflineTest {
	@Test
	void catalogRoundTripsPackageAndReleaseNamesIncludingZeroPatches() {
		Stream.of(values()).forEach(release -> {
			String[] numbers = release.name().substring(1).split("_");
			String minor = numbers[0] + "." + numbers[1];
			String full = minor + "." + numbers[2];
			String display = numbers[2].equals("0") ? minor : full;
			assertEquals(numbers[0], release.asMajor(), release.name());
			assertEquals(minor, release.asMinor(), release.name());
			assertEquals(display, release.asPatch(), release.name());
			assertSame(release, parse(release.name()));
			assertSame(release, parse(full));
			assertSame(release, parse(display));
			assertSame(release, parse(display + "-R0.1-SNAPSHOT"));
			assertTrue(versionsForProtocol(release.getProtocol()).contains(release), release.name());
		});
		assertNull(parse(null));
		assertNull(parse("1.21.11-rc-1"));
		assertNull(parse("26.4.1-pre1"));
	}

	@Test
	void sharedProtocolReportsAllReleasesInOrderAndNeverSelectsAServerAdapter() {
		List<BukkitVersion> releases = versionsForProtocol(775);
		assertEquals(List.of(v26_1_0, v26_1_1, v26_1_2), releases);
		assertThrows(UnsupportedOperationException.class, () -> releases.add(v26_4_1));
		assertSame(v26_1_2, parseProtocol(775));
		assertSame(v1_4_2, versionsForProtocol(47).getFirst());
		assertSame(v1_8_9, parseProtocol(47));
		assertTrue(versionsForProtocol(-1).isEmpty());
		assertNull(parseProtocol(-1));
	}

	@Test
	void protocolAndResourcePackFormatsRemainIndependent() {
		assertEquals(774, v1_21_11.getProtocol());
		assertEquals(779, v26_4_1.getProtocol());
		assertEquals(new PackFormat(0, 0), v1_5_2.getPackFormat());
		assertEquals(new PackFormat(75, 0), v1_21_11.getPackFormat());
		assertEquals("104", v26_4_1.getPackFormat().toString());
		assertEquals("97.1", v26_3_0.getPackFormat().toString());
	}

	@Test
	void onlyExactSupportedPatchesSelectAdapters() {
		assertEquals(List.of(v1_21_11, v26_4_1), Stream.of(values()).filter(BukkitVersion::isSupported).toList());
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getMinecraftVersion).thenReturn("1.21.11", "26.4.1", "26.4", "999.1");
			assertSame(v1_21_11, requireSupported());
			assertSame(v26_4_1, requireSupported());
			assertThrows(UnsupportedOperationException.class, BukkitVersion::requireSupported);
			assertThrows(UnsupportedOperationException.class, BukkitVersion::requireSupported);
		}
	}

	@ParameterizedTest
	@CsvSource({
			"1.21.9, 1.21.9, v1_21_9, false",
			"1.21.11, 1.21.11, v1_21_11, true",
			"26.4.0, 26.4, v26_4_0, true",
			"999.5.0, 999.5, , true",
			"999.10.2, 999.10.2, , true",
			"26.4.1-rc-1, , , false"
	})
	void minimumVersionCheckUsesNumericReleaseEvenOutsideTheCatalog(String server, String display, BukkitVersion known, boolean meetsMinimum) {
		Map<BukkitVersion, Boolean> cache = Tools.getRequireServerVersionCache();
		Boolean previous = cache.remove(v1_21_11);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getMinecraftVersion).thenReturn(server);
			assertSame(known, current());
			assertEquals(display, currentAsPatch());
			assertEquals(meetsMinimum, Tools.requireBukkitVersion(v1_21_11));
		} finally {
			if (previous == null) cache.remove(v1_21_11);
			else cache.put(v1_21_11, previous);
		}
	}

	@Test
	void proxyDoesNotReadTheBukkitServerOrLoadItsAdapter() {
		try (MockedStatic<Platform> platform = mockStatic(Platform.class); MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			platform.when(Platform::get).thenReturn(Platform.VELOCITY);
			assertNull(current());
			assertNull(currentAsPatch());
			assertTrue(Tools.requireBukkitVersion(v26_4_1));
			assertThrows(UnsupportedOperationException.class, BukkitVersion::requireSupported);
			bukkit.verifyNoInteractions();
		}
	}
}