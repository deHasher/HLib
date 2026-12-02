package net.dehasher.hlib.hook;

import com.nexomc.nexo.NexoPlugin;
import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.glyphs.GlyphTag;
import com.nexomc.nexo.glyphs.ShiftTag;
import com.nexomc.nexo.items.ItemBuilder;
import net.dehasher.hlib.file.configuration.ConfigurationSection;
import net.dehasher.hlib.file.configuration.file.YamlConfiguration;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class NexoHook {

	public static TagResolver glyphTag() {
		return GlyphTag.INSTANCE.getRESOLVER();
	}

	public static TagResolver shiftTag() {
		return ShiftTag.INSTANCE.getRESOLVER();
	}

	public static NexoPlugin getPlugin() {
		return NexoPlugin.instance();
	}

	public static boolean isCustomItem(ItemStack item) {
		return item != null && NexoItems.exists(item);
	}

	public static @Nullable ItemBuilder getCustomItem(ItemStack item) {
		if (item == null) return null;
		return NexoItems.builderFromItem(item);
	}

	public static @Nullable ItemBuilder getCustomItem(String itemId) {
		String cleanItemId = cleanItemId(itemId);
		if (cleanItemId == null) return null;
		return NexoItems.itemFromId(cleanItemId);
	}

	public static boolean hasPermission(ItemBuilder customItem) {
		return getPermission(customItem) != null;
	}

	public static @Nullable String getPermission(ItemBuilder customItem) {
		ConfigurationSection config = getItemConfig(customItem);
		return config != null ? config.getString("permission") : null;
	}

	public static boolean hasItemModel(ItemBuilder customItem) {
		return customItem != null && customItem.hasItemModel();
	}

	public static boolean hasCustomModelData(ItemBuilder customItem) {
		return getCustomModelData(customItem) != null;
	}

	public static @Nullable Integer getCustomModelData(ItemBuilder customItem) {
		if (customItem == null) return null;
		return customItem.getNexoMeta().getCustomModelData();
	}

	public static @Nullable String getItemModel(ItemBuilder customItem) {
		if (customItem == null || !customItem.hasItemModel()) return null;

		Key key = customItem.getItemModel();
		return key != null ? key.toString() : null;
	}

	public static @Nullable File getItemConfigFile(ItemBuilder customItem) {
		return getItemConfigFile(getId(customItem));
	}

	public static @Nullable File getItemConfigFile(String itemId) {
		String cleanItemId = cleanItemId(itemId);
		if (cleanItemId == null) return null;

		return NexoItems.itemMap().entrySet().stream()
				.filter(entry -> entry.getValue().containsKey(cleanItemId))
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
	}

	public static @Nullable ConfigurationSection getItemConfig(ItemBuilder customItem) {
		return getItemConfig(getId(customItem));
	}

	public static @Nullable ConfigurationSection getItemConfig(String itemId) {
		String cleanItemId = cleanItemId(itemId);
		if (cleanItemId == null) return null;

		File configFile = getItemConfigFile(cleanItemId);
		if (configFile == null) return null;

		YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
		return config.getConfigurationSection(cleanItemId);
	}

	public static @Nullable String getId(ItemBuilder customItem) {
		if (customItem == null) return null;
		return NexoItems.idFromItem(customItem);
	}

	public static @Nullable String cleanItemId(String itemId) {
		if (itemId == null) return null;

		int index = itemId.lastIndexOf(":");
		String cleanItemId = (index >= 0 ? itemId.substring(index + 1) : itemId).trim();
		return cleanItemId.isEmpty() ? null : cleanItemId;
	}

	public static String filterGlyphs(String text) {
		return filterGlyphs(text, Set.of());
	}

	public static String filterGlyphs(String text, List<String> allowedGlyphPermissions) {
		return filterGlyphs(text, Set.copyOf(allowedGlyphPermissions));
	}

	public static String filterGlyphs(String text, Set<String> allowedGlyphPermissions) {
		if (text == null || text.isEmpty()) return text;
		return removeBlockedGlyphs(text, getBlockedGlyphs(allowedGlyphPermissions));
	}

	public static List<String> filterGlyphs(List<String> lines) {
		return filterGlyphs(lines, Set.of());
	}

	public static List<String> filterGlyphs(List<String> lines, List<String> allowedGlyphPermissions) {
		return filterGlyphs(lines, Set.copyOf(allowedGlyphPermissions));
	}

	public static List<String> filterGlyphs(List<String> lines, Set<String> allowedGlyphPermissions) {
		if (lines == null || lines.isEmpty()) return lines;

		Set<Integer> blockedGlyphs = getBlockedGlyphs(allowedGlyphPermissions);
		if (blockedGlyphs.isEmpty()) return lines;

		if (lines.stream()
				.filter(Objects::nonNull)
				.flatMapToInt(String::codePoints)
				.noneMatch(blockedGlyphs::contains)) return lines;

		return lines.stream()
				.map(line -> removeBlockedGlyphs(line, blockedGlyphs))
				.collect(Collectors.toCollection(ArrayList::new));
	}

	public static boolean hasBlockedGlyphs(String text) {
		return hasBlockedGlyphs(text, Set.of());
	}

	public static boolean hasBlockedGlyphs(String text, List<String> allowedGlyphPermissions) {
		return hasBlockedGlyphs(text, Set.copyOf(allowedGlyphPermissions));
	}

	public static boolean hasBlockedGlyphs(String text, Set<String> allowedGlyphPermissions) {
		if (text == null || text.isEmpty()) return false;

		Set<Integer> blockedGlyphs = getBlockedGlyphs(allowedGlyphPermissions);
		return !blockedGlyphs.isEmpty() && text.codePoints().anyMatch(blockedGlyphs::contains);
	}

	public static boolean hasBlockedGlyphs(List<String> lines) {
		return hasBlockedGlyphs(lines, Set.of());
	}

	public static boolean hasBlockedGlyphs(List<String> lines, List<String> allowedGlyphPermissions) {
		return hasBlockedGlyphs(lines, Set.copyOf(allowedGlyphPermissions));
	}

	public static boolean hasBlockedGlyphs(List<String> lines, Set<String> allowedGlyphPermissions) {
		if (lines == null || lines.isEmpty()) return false;

		Set<Integer> blockedGlyphs = getBlockedGlyphs(allowedGlyphPermissions);
		return !blockedGlyphs.isEmpty() && lines.stream()
				.filter(Objects::nonNull)
				.flatMapToInt(String::codePoints)
				.anyMatch(blockedGlyphs::contains);
	}

	private static Set<Integer> getBlockedGlyphs(Set<String> allowedGlyphPermissions) {
		return getPlugin().fontManager().glyphs().stream()
				.filter(glyph -> !allowedGlyphPermissions.contains(glyph.getPermission()))
				.flatMap(glyph -> glyph.getUnicodes().stream())
				.flatMapToInt(String::codePoints)
				.boxed()
				.collect(Collectors.toSet());
	}

	private static String removeBlockedGlyphs(String text, Set<Integer> blockedGlyphs) {
		if (text == null || text.isEmpty() || blockedGlyphs.isEmpty()) return text;
		if (text.codePoints().noneMatch(blockedGlyphs::contains)) return text;

		return text.codePoints()
				.filter(codePoint -> !blockedGlyphs.contains(codePoint))
				.collect(() -> new StringBuilder(text.length()), StringBuilder::appendCodePoint, StringBuilder::append)
				.toString();
	}
}