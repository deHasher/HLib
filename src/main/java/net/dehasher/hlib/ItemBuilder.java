package net.dehasher.hlib;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.common.collect.Lists;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.tr7zw.changeme.nbtapi.NBT;
import de.tr7zw.changeme.nbtapi.iface.ReadWriteNBT;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import lombok.Getter;
import net.dehasher.hlib.controller.StorageController;
import net.dehasher.hlib.data.CompiledPattern;
import net.dehasher.hlib.data.Plugin;
import net.dehasher.hlib.hook.NexoHook;
import net.dehasher.hlib.hook.PlaceholderAPIHook;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockState;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@SuppressWarnings("UnstableApiUsage")
public class ItemBuilder {
	private Material material;
	private final ItemStack referenceItem;
	private final List<BiFunction<ItemStack, Player, ItemStack>> operations;
	private final Map<String, String> nbt;
	@Getter
	private String name;
	@Getter
	private List<String> lore;
	private boolean guiItem;

	public static ItemBuilder create() {
		return new ItemBuilder();
	}

	public static ItemBuilder create(Material material) {
		return create().setMaterial(Objects.requireNonNull(material, "material"));
	}

	public static ItemBuilder create(ItemBuilder template) {
		return new ItemBuilder(Objects.requireNonNull(template, "template"));
	}

	public static ItemBuilder create(ItemStack item) {
		return new ItemBuilder(Objects.requireNonNull(item, "item"));
	}

	private ItemBuilder() {
		this.material = Material.STONE;
		this.referenceItem = null;
		this.operations = Lists.newArrayList();
		this.nbt = new ConcurrentHashMap<>();
		this.name = "";
		this.lore = List.of();
		this.guiItem = true;
	}

	private ItemBuilder(ItemStack item) {
		this.material = item.getType();
		this.referenceItem = item.clone();
		this.operations = Lists.newArrayList();
		this.nbt = new ConcurrentHashMap<>();
		this.name = null;
		this.lore = List.of();
		this.guiItem = false;
	}

	private ItemBuilder(ItemBuilder template) {
		this.material = template.material;
		this.referenceItem = template.referenceItem == null ? null : template.referenceItem.clone();
		this.operations = Lists.newArrayList(template.operations);
		this.nbt = new ConcurrentHashMap<>(template.nbt);
		this.name = template.name;
		this.lore = List.copyOf(template.lore);
		this.guiItem = template.guiItem;
	}

	@SuppressWarnings("UnusedReturnValue")
	public ItemBuilder setMaterial(Material material) {
		if (material != null) this.material = material;
		return this;
	}

	public ItemBuilder setMaterial(String material) {
		return setMaterial(material, null);
	}

	public ItemBuilder setMaterial(String material, Player player) {
		return setMaterial(material, player, Material.STONE);
	}

	public ItemBuilder setMaterial(String material, Player player, Material fallback) {
		Material defaultMaterial = fallback != null ? fallback : Material.STONE;
		if (material == null || material.isBlank()) return setMaterial(defaultMaterial);
		material = PlaceholderAPIHook.setPlaceholders(player, material);
		if (Plugin.NEXO.isEnabled()) {
			com.nexomc.nexo.items.ItemBuilder custom = NexoHook.getCustomItem(material);
			if (custom != null) {
				ItemStack item = custom.getFinalItemStack();
				if (item != null) {
					material = item.getType().name();
					if (NexoHook.hasItemModel(custom)) setItemModel(NexoHook.getItemModel(custom));
					else setCustomModelData(NexoHook.getCustomModelData(custom));
				}
			}
		}
		if (material.contains(":")) material = defaultMaterial.name();
		Material resolved = Material.matchMaterial(material);
		return setMaterial(resolved != null ? resolved : defaultMaterial);
	}

	public ItemBuilder setGuiItem(boolean guiItem) {
		this.guiItem = guiItem;
		return this;
	}

	public ItemBuilder clearName() {
		this.name = null;
		return editMeta(meta -> meta.displayName(null));
	}

	public ItemBuilder setName(String name) {
		if (name == null) return this;
		this.name = name;
		return editMetaForPlayer((meta, player) -> meta.displayName(net.dehasher.hlib.Color.componentFor(player, name)));
	}

	public ItemBuilder setNameComponent(Component name) {
		this.name = null;
		return editMeta(meta -> meta.displayName(name));
	}

	public ItemBuilder setItemName(String name) {
		return editMetaForPlayer((meta, player) -> meta.itemName(name == null ? null : net.dehasher.hlib.Color.componentFor(player, name)));
	}

	public ItemBuilder setItemNameComponent(Component name) {
		return editMeta(meta -> meta.itemName(name));
	}

	public ItemBuilder setLore(List<String> lore) {
		List<String> snapshot = lore == null ? List.of() : List.copyOf(lore);
		this.lore = snapshot;
		return editMetaForPlayer((meta, player) -> meta.lore(snapshot.stream().map(line -> net.dehasher.hlib.Color.componentFor(player, line)).toList()));
	}

	public ItemBuilder setLoreComponents(List<? extends Component> lore) {
		List<Component> snapshot = lore == null ? List.of() : List.copyOf(lore);
		this.lore = List.of();
		return editMeta(meta -> meta.lore(snapshot));
	}

	public ItemBuilder addLore(String... lines) {
		List<String> snapshot = List.of(lines);
		List<String> combined = Lists.newArrayList(lore);
		combined.addAll(snapshot);
		this.lore = List.copyOf(combined);
		return editMetaForPlayer((meta, player) -> {
			List<Component> existing = meta.lore();
			List<Component> current = existing == null ? Lists.newArrayList() : Lists.newArrayList(existing);
			snapshot.forEach(line -> current.add(net.dehasher.hlib.Color.componentFor(player, line)));
			meta.lore(current);
		});
	}

	public ItemBuilder clearLore() {
		return setLore(List.of());
	}

	public ItemBuilder setAmount(Integer amount) {
		Objects.requireNonNull(amount, "amount");
		if (amount < 1) throw new IllegalArgumentException("Item amount must be positive");
		return editItem(item -> item.setAmount(amount));
	}

	public ItemBuilder setDamage(int damage) {
		if (damage < 0) throw new IllegalArgumentException("Item damage must not be negative");
		return editMeta(Damageable.class, meta -> meta.setDamage(damage));
	}

	public ItemBuilder setMaxDamage(Integer maximum) {
		if (maximum != null && maximum < 1) throw new IllegalArgumentException("Maximum damage must be positive");
		return editMeta(Damageable.class, meta -> meta.setMaxDamage(maximum));
	}

	public ItemBuilder setMaxStackSize(Integer maximum) {
		if (maximum != null && (maximum < 1 || maximum > 99)) throw new IllegalArgumentException("Maximum stack size must be between 1 and 99");
		return editMeta(meta -> meta.setMaxStackSize(maximum));
	}

	public ItemBuilder setUnbreakable(boolean unbreakable) {
		return editMeta(meta -> meta.setUnbreakable(unbreakable));
	}

	public ItemBuilder setGlowing(boolean glowing) {
		return setGlintOverride(glowing ? true : null);
	}

	public ItemBuilder setGlintOverride(Boolean override) {
		return editMeta(meta -> meta.setEnchantmentGlintOverride(override));
	}

	public ItemBuilder setRarity(ItemRarity rarity) {
		return editMeta(meta -> meta.setRarity(rarity));
	}

	public ItemBuilder setEnchantable(Integer enchantable) {
		return editMeta(meta -> meta.setEnchantable(enchantable));
	}

	public ItemBuilder setGlider(boolean glider) {
		return editMeta(meta -> meta.setGlider(glider));
	}

	public ItemBuilder setHideTooltip(boolean hidden) {
		return editMeta(meta -> meta.setHideTooltip(hidden));
	}

	public ItemBuilder setTooltipStyle(NamespacedKey style) {
		return editMeta(meta -> meta.setTooltipStyle(style));
	}

	public ItemBuilder setUseRemainder(ItemStack remainder) {
		ItemStack snapshot = remainder == null ? null : remainder.clone();
		return editMeta(meta -> meta.setUseRemainder(snapshot == null ? null : snapshot.clone()));
	}

	public ItemBuilder setCustomModelData(Integer value) {
		if (value == null || value < 1) return clearCustomModelData();
		return editCustomModelData(component -> component.setFloats(List.of(value.floatValue())));
	}

	public ItemBuilder editCustomModelData(Consumer<CustomModelDataComponent> editor) {
		Objects.requireNonNull(editor, "editor");
		return editMeta(meta -> {
			CustomModelDataComponent component = meta.getCustomModelDataComponent();
			editor.accept(component);
			meta.setCustomModelDataComponent(component);
		});
	}

	public ItemBuilder clearCustomModelData() {
		return editMeta(meta -> meta.setCustomModelDataComponent(null));
	}

	public ItemBuilder setItemModel(String modelPath) {
		if (modelPath == null || modelPath.isEmpty()) return clearItemModel();
		NamespacedKey model = NamespacedKey.fromString(modelPath);
		if (model == null) throw new IllegalArgumentException("Invalid item model: " + modelPath);
		return editMeta(meta -> meta.setItemModel(model));
	}

	public ItemBuilder clearItemModel() {
		return editMeta(meta -> meta.setItemModel(null));
	}

	public ItemBuilder addEnchantments(Enchantment enchantment, Integer level) {
		return addEnchantment(enchantment, Objects.requireNonNull(level, "level"));
	}

	public ItemBuilder addEnchantment(Enchantment enchantment, int level) {
		Objects.requireNonNull(enchantment, "enchantment");
		return editMeta(meta -> meta.addEnchant(enchantment, level, true));
	}

	public ItemBuilder removeEnchantment(Enchantment enchantment) {
		Objects.requireNonNull(enchantment, "enchantment");
		return editMeta(meta -> meta.removeEnchant(enchantment));
	}

	public ItemBuilder clearEnchantments() {
		return editMeta(ItemMeta::removeEnchantments);
	}

	public ItemBuilder addStoredEnchantment(Enchantment enchantment, int level) {
		Objects.requireNonNull(enchantment, "enchantment");
		return editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchantment, level, true));
	}

	public ItemBuilder removeStoredEnchantment(Enchantment enchantment) {
		Objects.requireNonNull(enchantment, "enchantment");
		return editMeta(EnchantmentStorageMeta.class, meta -> meta.removeStoredEnchant(enchantment));
	}

	public ItemBuilder clearStoredEnchantments() {
		return editMeta(EnchantmentStorageMeta.class, meta -> Set.copyOf(meta.getStoredEnchants().keySet()).forEach(meta::removeStoredEnchant));
	}

	public ItemBuilder addAttributeModifier(Attribute attribute, AttributeModifier modifier) {
		Objects.requireNonNull(attribute, "attribute");
		Objects.requireNonNull(modifier, "modifier");
		return editMeta(meta -> meta.addAttributeModifier(attribute, modifier));
	}

	public ItemBuilder removeAttributeModifiers(Attribute attribute) {
		Objects.requireNonNull(attribute, "attribute");
		return editMeta(meta -> meta.removeAttributeModifier(attribute));
	}

	public ItemBuilder clearAttributeModifiers() {
		return editMeta(meta -> meta.setAttributeModifiers(null));
	}

	public ItemBuilder hideItemFlags(boolean hideItemFlags) {
		return editMeta(meta -> {
			if (hideItemFlags) meta.addItemFlags(ItemFlag.values());
			else meta.removeItemFlags(ItemFlag.values());
		});
	}

	public ItemBuilder addItemFlag(ItemFlag itemFlag) {
		if (itemFlag == null) return this;
		return editMeta(meta -> meta.addItemFlags(itemFlag));
	}

	public ItemBuilder addItemFlags(ItemFlag... flags) {
		ItemFlag[] snapshot = flags.clone();
		return editMeta(meta -> meta.addItemFlags(snapshot.clone()));
	}

	public ItemBuilder addItemFlags(List<String> flagStrings) {
		flagStrings.forEach(flagString -> {
			if (flagString == null) return;
			try {
				addItemFlag(ItemFlag.valueOf(flagString.toUpperCase()));
			} catch (IllegalArgumentException _) {}
		});
		return this;
	}

	public ItemBuilder removeItemFlags(ItemFlag... flags) {
		ItemFlag[] snapshot = flags.clone();
		return editMeta(meta -> meta.removeItemFlags(snapshot.clone()));
	}

	public ItemBuilder clearItemFlags() {
		return hideItemFlags(false);
	}

	public ItemBuilder setHeadTexture(String texture) {
		return setHeadTexture(null, null, texture);
	}

	public ItemBuilder setHeadTexture(UUID uuid, String name, String texture) {
		String hash = normalizeHeadTexture(texture);
		UUID profileId = uuid == null ? UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.UTF_8)) : uuid;
		String profileName = name == null || name.isEmpty() ? null : name;
		String value = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/" + hash + "\"}}}").getBytes(StandardCharsets.UTF_8));
		return editMeta(meta -> {
			if (!(meta instanceof SkullMeta skull)) return;
			if (hash.isEmpty()) {
				skull.setPlayerProfile(null);
				return;
			}
			PlayerProfile profile = Bukkit.createProfileExact(profileId, profileName);
			profile.setProperty(new ProfileProperty("textures", value));
			skull.setPlayerProfile(profile);
		});
	}

	// Модифицировать голову.
	public ItemBuilder setHeadProfile(UUID uuid, String name, String textures) {
		UUID profileId = uuid == null ? UUID.randomUUID() : uuid;
		String profileName = name == null || name.isEmpty() ? null : name;
		String property = textures == null || textures.isEmpty() ? "null" : textures;
		return editMeta(SkullMeta.class, meta -> {
			PlayerProfile profile = Bukkit.createProfileExact(profileId, profileName);
			profile.setProperty(new ProfileProperty("textures", property));
			meta.setPlayerProfile(profile);
		});
	}

	public ItemBuilder setHeadProfile(PlayerProfile profile) {
		PlayerProfile snapshot = Objects.requireNonNull(profile, "profile").clone();
		return editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(snapshot.clone()));
	}

	public ItemBuilder setHeadOwner(OfflinePlayer owner) {
		Objects.requireNonNull(owner, "owner");
		return editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(owner));
	}

	public ItemBuilder clearHeadProfile() {
		return editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(null));
	}

	public ItemBuilder setNoteBlockSound(NamespacedKey sound) {
		return editMeta(SkullMeta.class, meta -> meta.setNoteBlockSound(sound));
	}

	public static String normalizeHeadTexture(String texture) {
		if (texture == null || texture.isEmpty()) return "";
		if (CompiledPattern.MINECRAFT_TEXTURE_HASH.matches(texture)) return texture.toLowerCase();
		try {
			JsonObject data = JsonParser.parseString(new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8)).getAsJsonObject();
			URI uri = URI.create(data.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString());
			String scheme = uri.getScheme();
			String host = uri.getHost();
			String path = uri.getPath();
			if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))
					|| host == null || !host.equalsIgnoreCase("textures.minecraft.net") || uri.getRawUserInfo() != null || uri.getPort() != -1
					|| uri.getRawQuery() != null || uri.getRawFragment() != null || path == null || !path.startsWith("/texture/")) {
				throw new IllegalArgumentException("Invalid Minecraft texture URL");
			}
			String hash = path.substring("/texture/".length());
			if (!CompiledPattern.MINECRAFT_TEXTURE_HASH.matches(hash)) throw new IllegalArgumentException("Invalid Minecraft texture hash");
			return hash.toLowerCase();
		} catch (RuntimeException exception) {
			throw new IllegalArgumentException("Expected a Minecraft texture hash or a base64 texture property", exception);
		}
	}

	public ItemBuilder setBaseColor(DyeColor color) {
		Objects.requireNonNull(color, "color");
		operations.add((item, _) -> {
			if (item.getType() == Material.SHIELD) {
				applyMeta(item, ShieldMeta.class, meta -> meta.setBaseColor(color));
				return item;
			}
			if (item.getType().name().endsWith("_BANNER") && !item.getType().name().endsWith("_WALL_BANNER")) {
				return item.withType(Material.valueOf(color.name() + "_BANNER"));
			}
			throw new IllegalArgumentException("Base color requires a banner or shield, got " + item.getType());
		});
		return this;
	}

	public ItemBuilder addPattern(String stringPattern) {
		if (stringPattern == null) return this;
		String[] parts = stringPattern.split(":");
		if (parts.length != 2) return this;
		DyeColor color = getDyeColor(parts[1]);
		if (color == null) return this;
		NamespacedKey key = NamespacedKey.fromString(parts[0].toLowerCase());
		if (key == null) return this;
		PatternType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN).get(key);
		if (type == null) return this;
		Pattern pattern = new Pattern(color, type);
		return editMeta(meta -> {
			if (meta instanceof BannerMeta banner) banner.addPattern(pattern);
		});
	}

	public ItemBuilder addPatterns(List<String> stringList) {
		stringList.forEach(this::addPattern);
		return this;
	}

	public ItemBuilder addPattern(Pattern pattern) {
		Objects.requireNonNull(pattern, "pattern");
		return editMeta(BannerMeta.class, meta -> meta.addPattern(pattern));
	}

	public ItemBuilder addPattern(DyeColor color, PatternType type) {
		return addPattern(new Pattern(Objects.requireNonNull(color, "color"), Objects.requireNonNull(type, "type")));
	}

	public ItemBuilder setPatterns(List<Pattern> patterns) {
		List<Pattern> snapshot = List.copyOf(patterns);
		return editMeta(BannerMeta.class, meta -> meta.setPatterns(snapshot));
	}

	public ItemBuilder removePattern(int index) {
		return editMeta(BannerMeta.class, meta -> meta.removePattern(index));
	}

	public ItemBuilder clearPatterns() {
		return setPatterns(List.of());
	}

	public ItemBuilder setArmorColor(Color color) {
		return editMeta(LeatherArmorMeta.class, meta -> meta.setColor(color));
	}

	public ItemBuilder setArmorTrim(ArmorTrim trim) {
		return editMeta(ArmorMeta.class, meta -> meta.setTrim(trim));
	}

	public ItemBuilder setPotionType(PotionType type) {
		return editMeta(PotionMeta.class, meta -> meta.setBasePotionType(type));
	}

	public ItemBuilder setPotionColor(Color color) {
		return editMeta(PotionMeta.class, meta -> meta.setColor(color));
	}

	public ItemBuilder addPotionEffect(PotionEffect effect) {
		return addPotionEffect(effect, true);
	}

	public ItemBuilder addPotionEffect(PotionEffect effect, boolean overwrite) {
		Objects.requireNonNull(effect, "effect");
		return editMeta(PotionMeta.class, meta -> meta.addCustomEffect(effect, overwrite));
	}

	public ItemBuilder removePotionEffect(PotionEffectType type) {
		Objects.requireNonNull(type, "type");
		return editMeta(PotionMeta.class, meta -> meta.removeCustomEffect(type));
	}

	public ItemBuilder clearPotionEffects() {
		return editMeta(PotionMeta.class, PotionMeta::clearCustomEffects);
	}

	public ItemBuilder setFireworkPower(int power) {
		if (power < 0 || power > 255) throw new IllegalArgumentException("Firework power must be between 0 and 255");
		return editMeta(FireworkMeta.class, meta -> meta.setPower(power));
	}

	public ItemBuilder addFireworkEffect(FireworkEffect effect) {
		Objects.requireNonNull(effect, "effect");
		return editMeta(FireworkMeta.class, meta -> meta.addEffect(effect));
	}

	public ItemBuilder setFireworkEffects(List<FireworkEffect> effects) {
		List<FireworkEffect> snapshot = List.copyOf(effects);
		return editMeta(FireworkMeta.class, meta -> {
			meta.clearEffects();
			meta.addEffects(snapshot);
		});
	}

	public ItemBuilder clearFireworkEffects() {
		return setFireworkEffects(List.of());
	}

	public ItemBuilder setFireworkStarEffect(FireworkEffect effect) {
		return editMeta(FireworkEffectMeta.class, meta -> meta.setEffect(effect));
	}

	public ItemBuilder setBookTitle(String title) {
		return editMeta(BookMeta.class, meta -> {
			if (!meta.setTitle(title)) throw new IllegalArgumentException("Book title exceeds the supported length");
		});
	}

	public ItemBuilder setBookAuthor(String author) {
		return editMeta(BookMeta.class, meta -> meta.setAuthor(author));
	}

	public ItemBuilder setBookGeneration(BookMeta.Generation generation) {
		return editMeta(BookMeta.class, meta -> meta.setGeneration(generation));
	}

	public ItemBuilder setBookPages(List<String> pages) {
		List<String> snapshot = List.copyOf(pages);
		return editItem(item -> {
			if (item.getType() == Material.WRITABLE_BOOK) {
				applyMeta(item, WritableBookMeta.class, meta -> meta.setPages(snapshot));
			} else {
				applyBookPages(item, snapshot.stream().map(net.dehasher.hlib.Color::component).toList());
			}
		});
	}

	public ItemBuilder setBookPageComponents(List<? extends Component> pages) {
		List<Component> snapshot = List.copyOf(pages);
		return editItem(item -> applyBookPages(item, snapshot));
	}

	public ItemBuilder setKnowledgeRecipes(List<NamespacedKey> recipes) {
		List<NamespacedKey> snapshot = List.copyOf(recipes);
		return editMeta(KnowledgeBookMeta.class, meta -> meta.setRecipes(snapshot));
	}

	public ItemBuilder setLodestone(Location location) {
		Location snapshot = location == null ? null : location.clone();
		return editMeta(CompassMeta.class, meta -> meta.setLodestone(snapshot == null ? null : snapshot.clone()));
	}

	public ItemBuilder setLodestoneTracked(boolean tracked) {
		return editMeta(CompassMeta.class, meta -> meta.setLodestoneTracked(tracked));
	}

	public ItemBuilder setBundleItems(List<ItemStack> items) {
		List<ItemStack> snapshot = copyItems(items);
		return editMeta(BundleMeta.class, meta -> meta.setItems(copyItems(snapshot)));
	}

	public ItemBuilder addBundleItem(ItemStack item) {
		ItemStack snapshot = Objects.requireNonNull(item, "item").clone();
		return editMeta(BundleMeta.class, meta -> meta.addItem(snapshot.clone()));
	}

	public ItemBuilder setChargedProjectiles(List<ItemStack> items) {
		List<ItemStack> snapshot = copyItems(items);
		return editMeta(CrossbowMeta.class, meta -> meta.setChargedProjectiles(copyItems(snapshot)));
	}

	public ItemBuilder addChargedProjectile(ItemStack item) {
		ItemStack snapshot = Objects.requireNonNull(item, "item").clone();
		return editMeta(CrossbowMeta.class, meta -> meta.addChargedProjectile(snapshot.clone()));
	}

	public ItemBuilder setMapView(MapView view) {
		return editMeta(MapMeta.class, meta -> meta.setMapView(view));
	}

	public ItemBuilder setMapColor(Color color) {
		return editMeta(MapMeta.class, meta -> meta.setColor(color));
	}

	public ItemBuilder setMapScaling(boolean scaling) {
		return editMeta(MapMeta.class, meta -> meta.setScaling(scaling));
	}

	public ItemBuilder editItem(Consumer<ItemStack> editor) {
		Objects.requireNonNull(editor, "editor");
		operations.add((item, _) -> {
			editor.accept(item);
			return item;
		});
		return this;
	}

	public ItemBuilder editMeta(Consumer<ItemMeta> editor) {
		return editMeta(ItemMeta.class, editor);
	}

	public <M extends ItemMeta> ItemBuilder editMeta(Class<M> type, Consumer<M> editor) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(editor, "editor");
		return editItem(item -> applyMeta(item, type, editor));
	}

	public <B extends BlockState> ItemBuilder editBlockState(Class<B> type, Consumer<B> editor) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(editor, "editor");
		return editMeta(BlockStateMeta.class, meta -> {
			BlockState state = meta.getBlockState();
			if (!type.isInstance(state)) throw new IllegalArgumentException("Expected block state " + type.getSimpleName() + ", got " + state.getClass().getSimpleName());
			editor.accept(type.cast(state));
			meta.setBlockState(state);
		});
	}

	public ItemBuilder editPersistentData(Consumer<PersistentDataContainer> editor) {
		Objects.requireNonNull(editor, "editor");
		return editMeta(meta -> editor.accept(meta.getPersistentDataContainer()));
	}

	public <P, C> ItemBuilder setPersistentData(NamespacedKey key, PersistentDataType<P, C> type, C value) {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(value, "value");
		C snapshot = type.getComplexType().cast(copyPersistentValue(value));
		return editPersistentData(container -> container.set(key, type, type.getComplexType().cast(copyPersistentValue(snapshot))));
	}

	public ItemBuilder removePersistentData(NamespacedKey key) {
		Objects.requireNonNull(key, "key");
		return editPersistentData(container -> container.remove(key));
	}

	public ItemBuilder editNBT(Consumer<ReadWriteNBT> editor) {
		Objects.requireNonNull(editor, "editor");
		return editItem(item -> NBT.modify(item, editor::accept));
	}

	public ItemBuilder editComponents(Consumer<ReadWriteNBT> editor) {
		Objects.requireNonNull(editor, "editor");
		return editItem(item -> NBT.modifyComponents(item, editor));
	}

	public <T> ItemBuilder setData(DataComponentType.Valued<T> type, T value) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(value, "value");
		return editItem(item -> item.setData(type, value));
	}

	public <T> ItemBuilder setData(DataComponentType.Valued<T> type, DataComponentBuilder<T> builder) {
		return setData(type, Objects.requireNonNull(builder, "builder").build());
	}

	public ItemBuilder setData(DataComponentType.NonValued type) {
		Objects.requireNonNull(type, "type");
		return editItem(item -> item.setData(type));
	}

	public ItemBuilder unsetData(DataComponentType type) {
		Objects.requireNonNull(type, "type");
		return editItem(item -> item.unsetData(type));
	}

	public ItemBuilder resetData(DataComponentType type) {
		Objects.requireNonNull(type, "type");
		return editItem(item -> item.resetData(type));
	}

	public ItemBuilder addNBT(String key, boolean value) {
		return addNBT(key, String.valueOf(value));
	}

	public ItemBuilder addNBT(String key, String value) {
		this.nbt.put(key, value);
		return this;
	}

	public boolean canGive(Player player) {
		return delivery(player) != null;
	}

	public boolean give(Player player) {
		ItemStack[] contents = delivery(player);
		if (contents == null) return false;
		player.getInventory().setStorageContents(contents);
		return true;
	}

	private ItemStack[] delivery(Player player) {
		if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Item delivery requires the main server thread");
		Objects.requireNonNull(player, "player");
		return delivery(build(player), player.getInventory().getStorageContents(), player.getInventory().getMaxStackSize());
	}

	private static ItemStack[] delivery(ItemStack item, ItemStack[] storage, int inventoryMaximum) {
		if (item.isEmpty()) return null;
		int maximum = Math.min(item.getMaxStackSize(), inventoryMaximum);
		if (maximum < 1) return null;
		ItemStack[] contents = Stream.of(storage).map(stored -> stored == null ? null : stored.clone()).toArray(ItemStack[]::new);
		int remaining = IntStream.range(0, contents.length).reduce(item.getAmount(), (left, slot) -> {
			ItemStack stored = contents[slot];
			if (left == 0 || stored == null || stored.isEmpty() || !stored.isSimilar(item)) return left;
			int added = Math.clamp(maximum - stored.getAmount(), 0, left);
			stored.setAmount(stored.getAmount() + added);
			return left - added;
		});
		remaining = IntStream.range(0, contents.length).reduce(remaining, (left, slot) -> {
			if (left == 0 || contents[slot] != null && !contents[slot].isEmpty()) return left;
			int added = Math.min(left, maximum);
			contents[slot] = item.clone();
			contents[slot].setAmount(added);
			return left - added;
		});
		return remaining == 0 ? contents : null;
	}

	public ItemStack build() {
		return build(null);
	}

	public ItemStack build(Player player) {
		ItemStack initial = referenceItem == null ? new ItemStack(material)
				: referenceItem.getType() == material ? referenceItem.clone() : referenceItem.withType(material);
		if (initial.getType().isAir()) return initial;
		if (referenceItem == null) {
			applyMeta(initial, ItemMeta.class, meta -> {
				meta.displayName(net.dehasher.hlib.Color.componentFor(player, ""));
				meta.lore(List.of());
			});
		}
		ItemStack item = operations.stream().reduce(initial, (current, operation) -> operation.apply(current, player), (_, result) -> result);
		if (guiItem && !item.getType().isAir()) {
			NBT.modify(item, data -> {
				ReadWriteNBT compound = data.getOrCreateCompound(StorageController.getGuiNBT());
				nbt.forEach((key, value) -> {
					if (value.equals("true") || value.equals("false")) compound.setBoolean(key, Boolean.parseBoolean(value));
					else compound.setString(key, value);
				});
			});
		}
		return item;
	}

	private ItemBuilder editMetaForPlayer(BiConsumer<ItemMeta, Player> editor) {
		operations.add((item, player) -> {
			applyMeta(item, ItemMeta.class, meta -> editor.accept(meta, player));
			return item;
		});
		return this;
	}

	private static <M extends ItemMeta> void applyMeta(ItemStack item, Class<M> type, Consumer<M> editor) {
		ItemMeta meta = item.getItemMeta();
		if (!type.isInstance(meta)) throw new IllegalArgumentException("Material " + item.getType() + " does not support " + type.getSimpleName());
		editor.accept(type.cast(meta));
		if (!item.setItemMeta(meta)) throw new IllegalArgumentException("Cannot apply " + type.getSimpleName() + " to " + item.getType());
	}

	private static void applyBookPages(ItemStack item, List<Component> pages) {
		applyMeta(item, WritableBookMeta.class, meta -> {
			if (!(meta instanceof BookMeta book)) throw new IllegalArgumentException("Material " + item.getType() + " does not support BookMeta");
			meta.setPages(List.of());
			if (!pages.isEmpty()) book.addPages(pages.toArray(Component[]::new));
		});
	}

	private static Object copyPersistentValue(Object value) {
		return switch (value) {
			case byte[] values -> values.clone();
			case int[] values -> values.clone();
			case long[] values -> values.clone();
			case PersistentDataContainer container -> {
				PersistentDataContainer copy = container.getAdapterContext().newPersistentDataContainer();
				container.copyTo(copy, true);
				yield copy;
			}
			case PersistentDataContainer[] containers -> Stream.of(containers).map(ItemBuilder::copyPersistentValue).toArray(Object[]::new);
			case List<?> values -> values.stream().map(ItemBuilder::copyPersistentValue).toList();
			default -> value;
		};
	}

	private static List<ItemStack> copyItems(List<ItemStack> items) {
		return items.stream().map(item -> Objects.requireNonNull(item, "item").clone()).toList();
	}

	private static DyeColor getDyeColor(String color) {
		if (color == null) return null;
		try {
			return DyeColor.valueOf(color.toUpperCase());
		} catch (IllegalArgumentException _) {
			try {
				String[] rgb = color.split(",");
				if (rgb.length != 3) return null;
				return DyeColor.getByColor(Color.fromRGB(Integer.parseInt(rgb[0]), Integer.parseInt(rgb[1]), Integer.parseInt(rgb[2])));
			} catch (IllegalArgumentException _) {}
		}
		return null;
	}
}