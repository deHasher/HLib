package net.dehasher.hlib;

import com.google.common.collect.Lists;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.Getter;
import net.dehasher.hlib.config.Info;
import net.dehasher.hlib.data.CompiledPattern;
import net.dehasher.hlib.data.Platform;
import net.dehasher.hlib.data.Plugin;
import net.dehasher.hlib.hook.NexoHook;
import net.dehasher.hlib.hook.PlaceholderAPIHook;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.TagPattern;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyFormat;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.stream.Stream;

public final class Color {

	private static final char SECTION_MARKER = Character.MIN_LOW_SURROGATE;
	private static final String PLAIN_DECORATIONS = "<!bold><!italic><!underlined><!strikethrough><!obfuscated>";
	private static final MiniMessage MINI_MESSAGE = MiniMessage.builder().emitVirtuals(false).build();

	@Getter
	private static final Map<String, Color> allColors = new ConcurrentHashMap<>();
	private static final MiniMessage PLAYER_TEXT = MiniMessage.builder().emitVirtuals(false).tags(TagResolver.resolver(
			StandardTags.color(), StandardTags.decorations(), StandardTags.gradient(), StandardTags.rainbow(), StandardTags.reset()
	)).build();

	public static final Color BLACK         = new Color("black", 0x000000);
	public static final Color DARK_BLUE     = new Color("dark_blue", 0x0000AA);
	public static final Color DARK_GREEN    = new Color("dark_green", 0x00AA00);
	public static final Color DARK_AQUA     = new Color("dark_aqua", 0x00AAAA);
	public static final Color DARK_RED      = new Color("dark_red", 0xAA0000);
	public static final Color DARK_PURPLE   = new Color("dark_purple", 0xAA00AA);
	public static final Color GOLD          = new Color("gold", 0xFFAA00);
	public static final Color GRAY          = new Color("gray", 0xAAAAAA);
	public static final Color DARK_GRAY     = new Color("dark_gray", 0x555555);
	public static final Color BLUE          = new Color("blue", 0x5555FF);
	public static final Color GREEN         = new Color("green", 0x55FF55);
	public static final Color AQUA          = new Color("aqua", 0x55FFFF);
	public static final Color RED           = new Color("red", 0xFF5555);
	public static final Color LIGHT_PURPLE  = new Color("light_purple", 0xFF55FF);
	public static final Color YELLOW        = new Color("yellow", 0xFFFF55);
	public static final Color WHITE         = new Color("white", 0xFFFFFF);
	public static final Color MAGIC         = new Color("obfuscated", null);
	public static final Color BOLD          = new Color("bold", null);
	public static final Color STRIKETHROUGH = new Color("strikethrough", null);
	public static final Color UNDERLINE     = new Color("underlined", null);
	public static final Color ITALIC        = new Color("italic", null);
	public static final Color RESET         = new Color("reset", null);

	private final String toString;

	@Getter
	private final Integer red;
	@Getter
	private final Integer green;
	@Getter
	private final Integer blue;

	private Color(String name, Integer rgb) {
		java.awt.Color color = rgb != null ? new java.awt.Color(rgb) : null;
		this.red = color != null ? color.getRed() : null;
		this.green = color != null ? color.getGreen() : null;
		this.blue = color != null ? color.getBlue() : null;
		this.toString = "<" + name + ">";
		getAllColors().put(name, this);
		if (name.contains("_")) getAllColors().put(name.replace("_", ""), this);
	}

	@Override
	public boolean equals(Object value) {
		if (this == value) return true;
		if (value == null || getClass() != value.getClass()) return false;

		Color other = (Color) value;

		return Objects.equals(this.toString, other.toString);
	}

	@Override
	public String toString() {
		return toString;
	}

	// Удалить цвета в строке.
	public static String clear(Object object) {
		if (object instanceof Component component) return plain(component);
		if (object instanceof String string) return plain(setComponent(string));
		return null;
	}

	// Выводим только текст из строки.
	public static String plain(Component component) {
		return PlainTextComponentSerializer.plainText().serialize(component);
	}

	// Сравниваем строки.
	public static boolean cleanEquals(String string1, String string2) {
		return Color.clear(string1).equals(Color.clear(string2));
	}

	// Сравниваем строки.
	public static boolean cleanEquals(Component string1, String string2) {
		return Color.clear(string1).equals(Color.clear(string2));
	}

	// Сравниваем строки.
	public static boolean cleanEquals(String string1, Component string2) {
		return Color.clear(string1).equals(Color.clear(string2));
	}

	// Сравниваем строки.
	public static boolean cleanEquals(Component string1, Component string2) {
		return Color.clear(string1).equals(Color.clear(string2));
	}

	// Сравниваем строки без учёта регистра.
	public static boolean cleanEqualsIgnoreCase(String string1, String string2) {
		return Color.clear(string1).equalsIgnoreCase(Color.clear(string2));
	}

	// Сравниваем строки без учёта регистра.
	public static boolean cleanEqualsIgnoreCase(Component string1, String string2) {
		return Color.clear(string1).equalsIgnoreCase(Color.clear(string2));
	}

	// Сравниваем строки без учёта регистра.
	public static boolean cleanEqualsIgnoreCase(String string1, Component string2) {
		return Color.clear(string1).equalsIgnoreCase(Color.clear(string2));
	}

	// Сравниваем строки без учёта регистра.
	public static boolean cleanEqualsIgnoreCase(Component string1, Component string2) {
		return Color.clear(string1).equalsIgnoreCase(Color.clear(string2));
	}

	// В случае ошибок возвращаем этот текст.
	public static String none() {
		return RED + "-" + Color.RESET;
	}

	// Покрасить список строк.
	public static List<String> set(List<String> list) {
		ArrayList<String> result = Lists.newArrayList();
		list.forEach(row -> result.add(set(row)));
		return result;
	}

	// Покрасить список строк.
	public static List<Component> setComponent(List<String> list) {
		ArrayList<Component> result = Lists.newArrayList();
		list.forEach(row -> result.add(setComponent(row)));
		return result;
	}

	public static Component setComponent(String template) {
		return component(template);
	}

	public static Component playerComponent(String text) {
		String clean = stripRawPlayerPlaceholders(text, null);
		Component component = deserialize(PLAYER_TEXT, playerMarkup(clean));
		if (clean.indexOf('<') < 0 || clean.indexOf(':') < 0) return component;
		BitSet removed = new BitSet();
		stripRawPlayerPlaceholders(plain(component), removed);
		return removed.isEmpty() ? component : removePlayerText(component, removed, new AtomicInteger());
	}

	private static Component removePlayerText(Component component, BitSet removed, AtomicInteger offset) {
		if (component instanceof TextComponent text) {
			String content = text.content();
			int start = offset.getAndAdd(content.length());
			int from = removed.nextSetBit(start);
			if (from >= 0 && from < start + content.length()) {
				component = text.content(retainedPlayerText(content, removed, start));
			}
		}
		if (component.children().isEmpty()) return component;
		return component.children(component.children().stream().map(child -> removePlayerText(child, removed, offset)).toList());
	}

	private static String playerMarkup(String text) {
		if (text.indexOf('&') < 0 && text.indexOf('§') < 0 && !text.contains("{#")) return text;
		boolean scoped = text.contains("</");
		return CompiledPattern.PLAYER_LEGACY_FORMAT.matcher(text).replaceAll(match ->
				Matcher.quoteReplacement(tagBoundary(text, match.start()) + playerFormat(match.group(), scoped)));
	}

	private static String tagBoundary(String text, int offset) {
		int start = offset;
		while (start > 0 && text.charAt(start - 1) == '\\') start--;
		return (offset - start) % 2 == 0 ? "" : "\\";
	}

	private static String playerFormat(String token, boolean scoped) {
		if (token.length() == 2) {
			LegacyFormat format = Objects.requireNonNull(LegacyComponentSerializer.parseChar(Character.toLowerCase(token.charAt(1))));
			TextColor color = format.color();
			if (color != null) return playerColorTag(color.asHexString(), scoped);
			if (format.decoration() != null) return "<" + format.decoration() + ">";
			return scoped ? playerColorTag("#ffffff", true) : "<reset>";
		}
		if (token.charAt(0) == '{' && token.charAt(8) == '>') return playerGradient(token, scoped);
		return playerColorTag(playerHex(token), scoped);
	}

	private static String playerColorTag(String color, boolean scoped) {
		return scoped ? "<" + color + ">" + PLAIN_DECORATIONS : "<reset><" + color + ">";
	}

	private static String playerGradient(String token, boolean scoped) {
		int end = token.length() - 10;
		EnumSet<TextDecoration> decorations = EnumSet.noneOf(TextDecoration.class);
		String body = CompiledPattern.PLAYER_LEGACY_CODE.matcher(token.substring(10, end)).replaceAll(match -> {
			if (match.group().length() == 2) {
				LegacyFormat format = Objects.requireNonNull(LegacyComponentSerializer.parseChar(Character.toLowerCase(match.group().charAt(1))));
				TextDecoration decoration = format.decoration();
				if (decoration != null) decorations.add(decoration);
			}
			return "";
		});
		if (body.isEmpty()) return "";
		StringBuilder styles = new StringBuilder();
		decorations.forEach(decoration -> styles.append('<').append(decoration).append('>'));
		String lastColor = token.substring(end + 1, end + 8);
		return (scoped ? PLAIN_DECORATIONS : "<reset>") + "<gradient:" + token.substring(1, 8) + ":" + lastColor + ">" + styles
				+ body + tagBoundary(body, body.length()) + "</gradient>" + playerColorTag(lastColor, scoped) + styles;
	}

	private static String playerHex(String token) {
		if (token.charAt(1) == '#') return token.substring(1, 8);
		StringBuilder hex = new StringBuilder("#");
		for (int index = 3; index < token.length(); index += 2) hex.append(token.charAt(index));
		return hex.toString();
	}

	public static Color getPlayerColor(String value) {
		if (value == null || value.isEmpty()) return null;
		String token = value.length() == 1 ? "&" + value : value;
		if (CompiledPattern.PLAYER_LEGACY_CODE.matches(token)) {
			if (token.length() == 2) {
				LegacyFormat format = Objects.requireNonNull(LegacyComponentSerializer.parseChar(Character.toLowerCase(token.charAt(1))));
				TextColor color = format.color();
				return color == null ? null : lookup(color.toString());
			}
			return get(playerHex(token));
		}
		Color color = lookup(value);
		return color != null && color.getRed() != null ? color : null;
	}

	// Покрасить строку.
	public static String set(String value) {
		return parse(value);
	}

	public static Color get(String value) {
		return Objects.requireNonNullElse(lookup(value), WHITE);
	}

	private static Color lookup(String value) {
		if (value == null) return null;
		value = value.toLowerCase();
		if (value.startsWith("<") && value.endsWith(">")) value = value.substring(1, value.length() - 1);
		if (value.startsWith("#")) value = value.substring(1);

		Color result = getAllColors().get(value);
		if (result != null) return result;

		String hex = "#" + value;
		result = getAllColors().get(hex);
		if (result != null) return result;
		java.awt.Color color = value.length() == 6 ? getCustomColor(value) : null;
		return color == null ? null : new Color(hex, color.getRGB());
	}

	public static java.awt.Color getCustomColor(String value) {
		try {
			return java.awt.Color.decode("#" + value.replace("#", ""));
		} catch (Throwable _) {
			return null;
		}
	}

	public static String parse(String message) {
		return serialize(component(message));
	}

	public static Component parseComponent(String message) {
		return component(message);
	}

	public static String render(Component component, Locale locale) {
		return plain(GlobalTranslator.render(component, locale));
	}

	public static List<Component> parseComponent(List<String> message) {
		return setComponent(message);
	}

	public static String serialize(Component component) {
		return MINI_MESSAGE.serialize(component);
	}

	public static String stripPlayerPlaceholders(String input) {
		return Objects.requireNonNullElse(cleanPlayerPlaceholders(input, null), "");
	}

	public static String[] stripPlayerPlaceholders(String[] arguments) {
		if (Stream.of(arguments).noneMatch(argument -> argument.indexOf('<') >= 0)) return arguments;
		StringJoiner joined = new StringJoiner(" ");
		Stream.of(arguments).forEach(joined::add);
		String input = joined.toString();
		BitSet removed = new BitSet();
		String clean = cleanPlayerPlaceholders(input, removed);
		if (clean == null) return null;
		if (removed.isEmpty()) return arguments;
		if (clean.isBlank()) return null;
		String[] result = arguments.clone();
		int offset = 0;
		for (int index = 0; index < arguments.length; index++) {
			result[index] = retainedPlayerText(arguments[index], removed, offset);
			offset += arguments[index].length() + 1;
		}
		return result;
	}

	private static String retainedPlayerText(String input, BitSet removed, int offset) {
		int start = removed.nextSetBit(offset);
		if (start < 0 || start >= offset + input.length()) return input;
		StringBuilder result = new StringBuilder(input.length());
		for (int index = 0; index < input.length(); index++) {
			if (!removed.get(offset + index)) result.append(input.charAt(index));
		}
		return result.toString();
	}

	private static String cleanPlayerPlaceholders(String input, BitSet removed) {
		String clean = stripRawPlayerPlaceholders(input, removed);
		if (clean.indexOf('<') < 0 || clean.indexOf(':') < 0) return clean;
		String visible = plain(deserialize(PLAYER_TEXT, playerMarkup(clean)));
		BitSet hidden = new BitSet();
		String expected = stripRawPlayerPlaceholders(visible, hidden);
		if (hidden.isEmpty()) return clean;
		BitSet masked = maskedPlayerRanges(clean, visible, hidden);
		if (masked == null) return null;
		String candidate = retainedPlayerText(clean, masked, 0);
		if (!candidate.equals(stripRawPlayerPlaceholders(candidate, null)) || !expected.equals(plain(deserialize(PLAYER_TEXT, playerMarkup(candidate))))) return null;
		if (removed != null) {
			int index = 0;
			for (int source = removed.nextClearBit(0); source < input.length(); source = removed.nextClearBit(source + 1)) {
				if (masked.get(index++)) removed.set(source);
			}
		}
		return candidate;
	}

	private static BitSet maskedPlayerRanges(String input, String visible, BitSet hidden) {
		int[] earliest = new int[visible.length()];
		int cursor = -1;
		for (int index = 0; index < visible.length(); index++) {
			cursor = input.indexOf(visible.charAt(index), cursor + 1);
			if (cursor < 0) return null;
			earliest[index] = cursor;
		}
		BitSet result = new BitSet();
		cursor = input.length();
		int end = -1;
		for (int index = visible.length() - 1; index >= 0; index--) {
			cursor = input.lastIndexOf(visible.charAt(index), cursor - 1);
			if (!hidden.get(index)) continue;
			if (end < 0) end = earliest[index];
			if (index == 0 || !hidden.get(index - 1)) {
				if (cursor < 0 || cursor > end) return null;
				result.set(cursor, end + 1);
				end = -1;
			}
		}
		return result;
	}

	private static String stripRawPlayerPlaceholders(String input, BitSet removed) {
		int first = input.indexOf('<');
		if (first < 0 || input.indexOf(':', first) < 0) return input;
		StringBuilder output = new StringBuilder(input.length()).append(input, 0, first);
		for (int index = first; index < input.length(); index++) {
			char current = input.charAt(index);
			if (current == ':') {
				int start = playerPlaceholderStart(output, "<papi");
				if (start < 0) start = playerPlaceholderStart(output, "<placeholderapi");
				if (start >= 0) {
					int end = playerPlaceholderEnd(input, index + 1);
					if (removed != null) {
						int begin = index;
						for (int count = output.length() - start; count > 0; count--) begin = removed.previousClearBit(begin - 1);
						removed.set(begin, end + 1);
					}
					output.setLength(start);
					index = end;
					continue;
				}
			}
			output.append(current);
		}
		return output.length() == input.length() ? input : output.toString();
	}

	private static int playerPlaceholderStart(StringBuilder output, String name) {
		int start = output.length() - name.length();
		return start >= 0 && output.charAt(start) == '<' && name.equalsIgnoreCase(output.substring(start)) ? start : -1;
	}

	private static int playerPlaceholderEnd(String input, int offset) {
		int depth = 1;
		char quote = 0;
		for (int index = offset; index < input.length(); index++) {
			char current = input.charAt(index);
			if (quote != 0) {
				if (current == '\\') index++;
				else if (current == quote) quote = 0;
			} else if (current == '\'' || current == '"') quote = current;
			else if (current == '<') depth++;
			else if (current == '>' && --depth == 0) return index;
		}
		return input.length();
	}

	public static String literal(String text) {
		return text.replace("\\", "\\\\").replace("<", "\\<");
	}

	public static Component componentFor(Object recipient, String message, TagResolver... tags) {
		return parse(message, platformTags(recipient), tags);
	}

	private static TagResolver platformTags(Object recipient) {
		return Platform.get() == Platform.BUKKIT ? Bukkit.placeholders(recipient) : TagResolver.empty();
	}

	public static Component component(String message, TagResolver... tags) {
		return parse(message, TagResolver.empty(), tags);
	}

	private static Component parse(String message, TagResolver platform, TagResolver... tags) {
		return parse(message, platform, Map.of(), tags);
	}

	private static Component parse(String message, TagResolver platform, Map<String, String> globals, TagResolver... tags) {
		String prefix = Objects.toString(globals.getOrDefault("prefix", Info.Placeholders.prefix), "");
		TagResolver site = Placeholder.unparsed("site_url", Objects.toString(globals.getOrDefault("site_url", Info.Placeholders.site_url), ""));
		TagResolver prefixTag = prefix.indexOf('§') < 0 && !CompiledPattern.PREFIX_TAG.find(prefix)
				? Placeholder.parsed("prefix", prefix)
				: TagResolver.resolver("prefix", (_, _) -> Tag.selfClosingInserting(deserialize(MINI_MESSAGE, prefix, site, platform)));
		TagResolver.Builder resolver = TagResolver.builder().resolver(platform).resolver(site).resolver(prefixTag).resolvers(tags);
		Component parsed = deserialize(MINI_MESSAGE, message == null ? "" : message, resolver.build());
		return parsed.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
	}

	private static Component deserialize(MiniMessage parser, String template, TagResolver... tags) {
		if (template.indexOf('§') < 0 || !CompiledPattern.COLOR.find(template)) return parser.deserialize(template, tags);
		String protectedTemplate = template.replace('§', SECTION_MARKER);
		Component parsed = parser.deserialize(protectedTemplate, tags);
		GsonComponentSerializer serializer = GsonComponentSerializer.gson();
		String json = serializer.serialize(parsed);
		StringBuilder restored = new StringBuilder(json.length());
		// Перебор всех символов в строке.
		json.codePoints().forEach(codePoint -> restored.appendCodePoint(codePoint == SECTION_MARKER ? '§' : codePoint));
		return serializer.deserialize(restored.toString());
	}

	public static Component component(String message) {
		return parse(message, TagResolver.empty());
	}

	public record Template(String text, Map<String, Component> bindings, Map<String, String> parsedBindings, Map<String, String> globals) {
		public Template {
			Objects.requireNonNull(text);
			bindings = Map.copyOf(bindings);
			parsedBindings = Map.copyOf(parsedBindings);
			if (!Collections.disjoint(bindings.keySet(), parsedBindings.keySet())) throw new IllegalArgumentException("Duplicate placeholder");
			globals = Map.copyOf(globals);
			if (!globals.isEmpty() && !globals.keySet().equals(Set.of("prefix", "site_url"))) throw new IllegalArgumentException("Invalid global placeholders");
		}

		public Template(String text, Map<String, Component> bindings, Map<String, String> parsedBindings) {
			this(text, bindings, parsedBindings, Map.of());
		}

		public Template(String text, Map<String, Component> bindings) {
			this(text, bindings, Map.of());
		}

		public boolean hasBindings() {
			return !bindings.isEmpty() || !parsedBindings.isEmpty() || !globals.isEmpty();
		}

		public Template forTransport() {
			if (!globals.isEmpty() || (!CompiledPattern.GLOBAL_MESSAGE_TAG.find(text) && parsedBindings.values().stream().noneMatch(CompiledPattern.GLOBAL_MESSAGE_TAG::find))) return this;
			return new Template(text, bindings, parsedBindings, Map.of("prefix", Objects.toString(Info.Placeholders.prefix, ""), "site_url", Objects.toString(Info.Placeholders.site_url, "")));
		}

		public Component componentFor(Object recipient, TagResolver... tags) {
			TagResolver.Builder resolver = TagResolver.builder();
			bindings.forEach((@TagPattern String name, Component value) -> resolver.resolver(Placeholder.component(name, value)));
			parsedBindings.forEach((@TagPattern String name, String value) -> resolver.resolver(Placeholder.parsed(name, value)));
			return parse(text, platformTags(recipient), globals, resolver.resolvers(tags).build());
		}

		public String encodeBindings() {
			GsonComponentSerializer serializer = GsonComponentSerializer.gson();
			JsonObject components = new JsonObject();
			bindings.forEach((name, value) -> components.add(name, serializer.serializeToTree(value)));
			JsonObject parsed = new JsonObject();
			parsedBindings.forEach(parsed::addProperty);
			JsonObject json = new JsonObject();
			json.add("components", components);
			json.add("parsed", parsed);
			if (!globals.isEmpty()) {
				JsonObject defaults = new JsonObject();
				globals.forEach(defaults::addProperty);
				json.add("globals", defaults);
			}
			return json.toString();
		}

		public static Template decode(String text, String encodedBindings) {
			try {
				JsonObject json = JsonParser.parseString(encodedBindings).getAsJsonObject();
				if (!Set.of("components", "parsed", "globals").containsAll(json.keySet())) throw new IllegalArgumentException("Invalid binding types");
				GsonComponentSerializer serializer = GsonComponentSerializer.gson();
				Map<String, Component> values = new HashMap<>();
				json.getAsJsonObject("components").entrySet().forEach(entry -> values.put(entry.getKey(), serializer.deserializeFromTree(entry.getValue())));
				Map<String, String> parsed = readStrings(json.getAsJsonObject("parsed"));
				return new Template(text, values, parsed, json.has("globals") ? readStrings(json.getAsJsonObject("globals")) : Map.of());
			} catch (RuntimeException e) {
				throw new IllegalArgumentException("Invalid MiniMessage bindings", e);
			}
		}

		private static Map<String, String> readStrings(JsonObject json) {
			Map<String, String> strings = new HashMap<>();
			json.asMap().forEach((name, value) -> {
				if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected placeholder text");
				strings.put(name, value.getAsString());
			});
			return strings;
		}
	}

	private static class Bukkit {
		private static TagResolver placeholders(Object recipient) {
			return TagResolver.resolver(PlaceholderAPIHook.resolver(recipient instanceof org.bukkit.entity.Player player ? player : null),
					TagResolver.resolver(Set.of("glyph", "g"), (args, context) -> Plugin.NEXO.isEnabled() ? NexoHook.glyphTag().resolve("glyph", args, context) : null),
					TagResolver.resolver("shift", (args, context) -> Plugin.NEXO.isEnabled() ? NexoHook.shiftTag().resolve("shift", args, context) : null));
		}
	}
}