package net.dehasher.hlib.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import net.dehasher.hlib.Color;
import net.dehasher.hlib.data.CompiledPattern;
import net.dehasher.hlib.data.Plugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;

public class PlaceholderAPIHook {
	private static final LegacyComponentSerializer EXTERNAL_TEXT = LegacyComponentSerializer.builder()
			.character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

	private static final TagResolver CMI_NEXO = TagResolver.resolver(deferredNexoTag("glyph", Set.of("g", "glyph")), deferredNexoTag("shift", Set.of("shift")));
	private static final String NONE = EXTERNAL_TEXT.serialize(Component.text("-", NamedTextColor.RED)) + LegacyComponentSerializer.SECTION_CHAR + "r";

	public static String none() {
		return NONE;
	}

	public static String output(Component component) {
		return EXTERNAL_TEXT.serialize(component);
	}

	public static TagResolver resolver(Player player) {
		return resolver(player, _ -> {});
	}

	private static TagResolver resolver(Player player, Consumer<Component> inspect) {
		Map<String, Tag> values = new ConcurrentHashMap<>();
		return TagResolver.resolver("papi", (args, _) -> {
			StringBuilder key = new StringBuilder(args.popOr("Missing PlaceholderAPI identifier").value());
			while (args.hasNext()) key.append(":").append(args.pop().value());
			return values.computeIfAbsent(key.toString(), identifier -> {
				String value = resolve(player, identifier);
				Component component = value.indexOf('§') >= 0 ? EXTERNAL_TEXT.deserialize(value) : Component.text(value);
				inspect.accept(component);
				return Tag.selfClosingInserting(component);
			});
		});
	}

	private static String resolve(Player player, String key) {
		String token = "%" + key + "%";
		if (!Plugin.PLACEHOLDER_API.isEnabled() || key.indexOf('%') >= 0) return "<papi:" + key + ">";
		String value = PlaceholderAPI.setPlaceholders(player, token);
		return token.equals(value) ? "<papi:" + key + ">" : value;
	}

	public static String renderCommand(Player player, String command) {
		return renderCommand(player, command, command);
	}

	public static String renderCommand(Player player, String template, String command) {
		if (command.isBlank()) return null;
		Matcher title = CompiledPattern.CMI_TITLE_COMMAND.matcher(command);
		boolean hasTitle = title.matches();
		Matcher originalTitle = title;
		if (!template.equals(command)) {
			originalTitle = CompiledPattern.CMI_TITLE_COMMAND.matcher(template);
			if (originalTitle.matches() != hasTitle) return null;
		}
		String arguments = hasTitle ? title.group(1) : command;
		if (arguments.chars().anyMatch(Character::isISOControl)) return null;
		Matcher placeholders = CompiledPattern.PAPI_TAG.matcher(arguments);
		StringBuilder output = new StringBuilder();
		while (placeholders.find()) {
			if (arguments.substring(0, placeholders.start()).stripLeading().chars().noneMatch(Character::isWhitespace)) return null;
			String value = resolve(player, placeholders.group(1));
			if (!CompiledPattern.COMMAND_ARGUMENT.matches(value)) return null;
			placeholders.appendReplacement(output, Matcher.quoteReplacement(value));
		}
		placeholders.appendTail(output);
		if (hasTitle) {
			String target = output.toString().stripTrailing();
			target = target.substring(target.lastIndexOf(' ') + 1);
			boolean dynamicTarget = !originalTitle.group(2).equals(target) || CompiledPattern.PAPI_TAG.find(title.group(2));
			if (dynamicTarget && (!CompiledPattern.PLAYER.matches(target) || target.equalsIgnoreCase("all"))) return null;
			AtomicBoolean valid = new AtomicBoolean(true);
			TagResolver placeholdersForTitle = resolver(player, value -> {
				if (!CompiledPattern.CMI_TITLE_LITERAL.matches(Color.plain(value))) valid.set(false);
			});
			Component message = Color.component(title.group(3), CMI_NEXO, placeholdersForTitle);
			if (!valid.get()) return null;
			output.append(output(message));
		}
		return output.toString();
	}

	private static TagResolver deferredNexoTag(String name, Set<String> aliases) {
		return TagResolver.resolver(aliases, (args, _) -> {
			StringJoiner nativeTag = new StringJoiner(":", "<" + name + ":", ">");
			nativeTag.add(args.popOr("Missing Nexo tag argument").value());
			while (args.hasNext()) nativeTag.add(args.pop().value());
			return Tag.selfClosingInserting(Component.keybind(nativeTag.toString()));
		});
	}

	public static String setPlaceholders(Player player, String input) {
		return CompiledPattern.PAPI_TAG.matcher(input).replaceAll(match -> Matcher.quoteReplacement(resolve(player, match.group(1))));
	}

	public static List<String> setPlaceholders(Player player, List<String> input) {
		return input.stream().map(line -> setPlaceholders(player, line)).toList();
	}
}