package net.dehasher.hlib.hook;

import com.nexomc.nexo.NexoPlugin;
import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import net.dehasher.hlib.file.configuration.ConfigurationSection;
import net.dehasher.hlib.file.configuration.file.YamlConfiguration;
import net.kyori.adventure.key.Key;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class NexoHook {
	public static NexoPlugin getPlugin() {
		return NexoPlugin.instance();
	}

	public static boolean isCustomItem(ItemStack item) {
		return item != null && NexoItems.exists(item);
	}

	public static ItemBuilder getCustomItem(ItemStack item) {
		if (item == null) return null;
		return NexoItems.builderFromItem(item);
	}

	public static ItemBuilder getCustomItem(String itemId) {
		String cleanItemId = cleanItemId(itemId);
		if (cleanItemId == null) return null;
		return NexoItems.itemFromId(cleanItemId);
	}

	public static boolean hasPermission(ItemBuilder customItem) {
		return getPermission(customItem) != null;
	}

	public static String getPermission(ItemBuilder customItem) {
		ConfigurationSection config = getItemConfig(customItem);
		return config.getString("permission");
	}

	public static boolean hasItemModel(ItemBuilder customItem) {
		return customItem != null && customItem.hasItemModel();
	}

	public static boolean hasCustomModelData(ItemBuilder customItem) {
		return customItem != null && customItem.getNexoMeta().getCustomModelData() != null;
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

	public static File getItemConfigFile(ItemBuilder customItem) {
		if (customItem == null) return null;
		return getItemConfigFile(NexoItems.idFromItem(customItem));
	}

	public static File getItemConfigFile(String itemId) {
		String cleanItemId = cleanItemId(itemId);
		if (cleanItemId == null) return null;
		return NexoItems.itemMap()
				.entrySet()
				.stream()
				.filter(entry -> entry.getValue().containsKey(cleanItemId))
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
	}

	public static ConfigurationSection getItemConfig(ItemBuilder customItem) {
		if (customItem == null) return null;
		return getItemConfig(NexoItems.idFromItem(customItem));
	}

	public static ConfigurationSection getItemConfig(String itemId) {
		File configFile = getItemConfigFile(itemId);
		if (configFile == null) return null;

		YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
		return config.getConfigurationSection(itemId);
	}

	public static String getId(ItemBuilder customItem) {
		if (customItem == null) return null;
		return NexoItems.idFromItem(customItem);
	}

	public static String cleanItemId(String itemId) {
		if (itemId == null) return null;
		int index = itemId.lastIndexOf(":");
		return (index >= 0 ? itemId.substring(index + 1) : itemId).trim();
	}

	public static String filterGlyphs(String text) {
		return filterGlyphs(text, Set.of());
	}

	public static String filterGlyphs(String text, List<String> allowedGlyphPermissions) {
		return filterGlyphs(text, Set.copyOf(allowedGlyphPermissions));
	}

	public static String filterGlyphs(String text, Set<String> allowedGlyphPermissions) {
		if (text == null || text.isEmpty()) return text;
		Set<Integer> blockedGlyphs = getPlugin().fontManager().glyphs().stream()
				.filter(glyph -> !allowedGlyphPermissions.contains(glyph.getPermission()))
				.flatMap(glyph -> glyph.getUnicodes().stream())
				.flatMapToInt(String::codePoints)
				.boxed()
				.collect(Collectors.toSet());
		if (blockedGlyphs.isEmpty()) return text;
		return text.codePoints()
				.filter(codePoint -> !blockedGlyphs.contains(codePoint))
				.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
				.toString();
	}
}