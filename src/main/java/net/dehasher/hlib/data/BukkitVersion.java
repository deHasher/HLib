package net.dehasher.hlib.data;

import lombok.Getter;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public enum BukkitVersion {
	v1_0_0(22),
	v1_0_1(22),

	v1_1_0(23),

	v1_2_1(28),
	v1_2_2(28),
	v1_2_3(28),
	v1_2_4(29),
	v1_2_5(29),

	v1_3_1(39),
	v1_3_2(39),

	v1_4_2(47),
	v1_4_4(49),
	v1_4_5(49),
	v1_4_6(51),
	v1_4_7(51),

	v1_5_0(60),
	v1_5_1(60),
	v1_5_2(61),

	v1_6_1(73, 1),
	v1_6_2(74, 1),
	v1_6_4(78, 1),

	v1_7_2(4, 1),
	v1_7_4(4, 1),
	v1_7_5(4, 1),
	v1_7_6(5, 1),
	v1_7_7(5, 1),
	v1_7_8(5, 1),
	v1_7_9(5, 1),
	v1_7_10(5, 1),

	v1_8_0(47, 1),
	v1_8_1(47, 1),
	v1_8_2(47, 1),
	v1_8_3(47, 1),
	v1_8_4(47, 1),
	v1_8_5(47, 1),
	v1_8_6(47, 1),
	v1_8_7(47, 1),
	v1_8_8(47, 1),
	v1_8_9(47, 1),

	v1_9_0(107, 2),
	v1_9_1(108, 2),
	v1_9_2(109, 2),
	v1_9_3(110, 2),
	v1_9_4(110, 2),

	v1_10_0(210, 2),
	v1_10_1(210, 2),
	v1_10_2(210, 2),

	v1_11_0(315, 3),
	v1_11_1(316, 3),
	v1_11_2(316, 3),

	v1_12_0(335, 3),
	v1_12_1(338, 3),
	v1_12_2(340, 3),

	v1_13_0(393, 4),
	v1_13_1(401, 4),
	v1_13_2(404, 4),

	v1_14_0(477, 4),
	v1_14_1(480, 4),
	v1_14_2(485, 4),
	v1_14_3(490, 4),
	v1_14_4(498, 4),

	v1_15_0(573, 5),
	v1_15_1(575, 5),
	v1_15_2(578, 5),

	v1_16_0(735, 5),
	v1_16_1(736, 5),
	v1_16_2(751, 6),
	v1_16_3(753, 6),
	v1_16_4(754, 6),
	v1_16_5(754, 6),

	v1_17_0(755, 7),
	v1_17_1(756, 7),

	v1_18_0(757, 8),
	v1_18_1(757, 8),
	v1_18_2(758, 8),

	v1_19_0(759, 9),
	v1_19_1(760, 9),
	v1_19_2(760, 9),
	v1_19_3(761, 12),
	v1_19_4(762, 13),

	v1_20_0(763, 15),
	v1_20_1(763, 15),
	v1_20_2(764, 18),
	v1_20_3(765, 22),
	v1_20_4(765, 22),
	v1_20_5(766, 32),
	v1_20_6(766, 32),

	v1_21_0(767, 34),
	v1_21_1(767, 34),
	v1_21_2(768, 42),
	v1_21_3(768, 42),
	v1_21_4(769, 46),
	v1_21_5(770, 55),
	v1_21_6(771, 63),
	v1_21_7(772, 64),
	v1_21_8(772, 64),
	v1_21_9(773, 69),
	v1_21_10(773, 69),
	v1_21_11(774, 75, 0, true),

	v26_1_0(775, 84),
	v26_1_1(775, 84),
	v26_1_2(775, 84),

	v26_2_0(776, 88),

	v26_3_0(777, 97, 1),

	v26_4_0(778, 104),
	v26_4_1(779, 104, 0, true);

	private static final Map<String, BukkitVersion> BY_VERSION = new ConcurrentHashMap<>();
	private static final Map<Integer, List<BukkitVersion>> BY_PROTOCOL = Stream.of(values())
			.collect(Collectors.groupingBy(BukkitVersion::getProtocol, Collectors.toUnmodifiableList()));

	static {
		Stream.of(values()).forEach(version -> {
			BY_VERSION.put(version.name(), version);
			BY_VERSION.put(version.asPatch(), version);
			if (version.name().endsWith("_0")) BY_VERSION.put(version.asPatch() + ".0", version);
		});
	}

	private final String value;
	@Getter
	private final int protocol;
	@Getter
	private final PackFormat packFormat;
	@Getter
	private final boolean supported;

	BukkitVersion(int protocol) {
		this(protocol, 0);
	}

	BukkitVersion(int protocol, int packMajor) {
		this(protocol, packMajor, 0, false);
	}

	BukkitVersion(int protocol, int packMajor, int packMinor) {
		this(protocol, packMajor, packMinor, false);
	}

	BukkitVersion(int protocol, int packMajor, int packMinor, boolean supported) {
		String version = name().substring(1).replace("_", ".");
		this.value = version.endsWith(".0") ? version.substring(0, version.length() - 2) : version;
		this.protocol = protocol;
		this.packFormat = new PackFormat(packMajor, packMinor);
		this.supported = supported;
	}

	public String asMajor() {
		return value.substring(0, value.indexOf("."));
	}

	public String asMinor() {
		return name().endsWith("_0") ? value : value.substring(0, value.lastIndexOf("."));
	}

	public String asPatch() {
		return value;
	}

	@Nullable
	public static BukkitVersion parse(@Nullable String version) {
		if (version == null) return null;
		int revision = version.indexOf("-R");
		if (revision > 0 && revision + 2 < version.length() && Character.isDigit(version.charAt(revision + 2))) version = version.substring(0, revision);
		return BY_VERSION.get(version);
	}

	public static List<BukkitVersion> versionsForProtocol(int protocol) {
		return BY_PROTOCOL.getOrDefault(protocol, List.of());
	}

	@Nullable
	public static BukkitVersion parseProtocol(int protocol) {
		List<BukkitVersion> versions = versionsForProtocol(protocol);
		return versions.isEmpty() ? null : versions.getLast();
	}

	@Nullable
	public static BukkitVersion current() {
		return parse(serverVersion());
	}

	@Nullable
	public static String currentAsPatch() {
		String version = serverVersion();
		if (version == null) return null;

		BukkitVersion release = parse(version);
		if (release != null) return release.asPatch();

		Matcher matcher = CompiledPattern.MINECRAFT_RELEASE.matcher(version);
		if (!matcher.matches()) return null;
		return version.endsWith(".0") ? matcher.group(1) : version;
	}

	public static BukkitVersion requireSupported() {
		String version = serverVersion();
		if (version == null) throw new UnsupportedOperationException("Bukkit server is unavailable");

		BukkitVersion server = parse(version);
		if (server == null || !server.isSupported()) throw new UnsupportedOperationException("Unsupported Minecraft server version: " + version);
		return server;
	}

	@Nullable
	private static String serverVersion() {
		if (Platform.get() != Platform.BUKKIT) return null;
		return Bukkit.getMinecraftVersion();
	}

	public record PackFormat(int major, int minor) {
		@Override
		public @NonNull String toString() {
			return minor == 0 ? Integer.toString(major) : major + "." + minor;
		}
	}
}