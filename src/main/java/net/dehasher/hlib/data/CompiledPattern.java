package net.dehasher.hlib.data;

import lombok.Getter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public enum CompiledPattern {
	LEGACY_TEXT_FORMAT_TOKEN(Pattern.compile("(?<gradient>\\{" + CompiledPattern.HASH_RGB + ">}[^{]*\\{" + CompiledPattern.HASH_RGB + "<})"
			+ "|\\{" + CompiledPattern.HASH_RGB + "}|[&§]" + CompiledPattern.HASH_RGB + "|(?i:[&§]x(?:[&§][0-9a-f]){6}|[&§][0-9a-fk-or])")),
	SECTION_SIGN_FORMAT_CODE(Pattern.compile("(?i:§(?:(?<styleReset>x(?:§[0-9a-f]){6}|[0-9a-fr])|[k-ox]))")),
	UNDASHED_UUID_GROUPS(Pattern.compile("([0-9a-fA-F]{8})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]+)")),
	PLAYER_NAME(Pattern.compile("^[a-zA-Z0-9_]{3,16}$")),
	DASHED_IDENTIFIER_32(Pattern.compile("[a-z0-9-]{1,32}")),
	FAWE_COMMAND_CHARACTERS(Pattern.compile("[a-zA-Z0-9_ /:,%]+")),
	TEXT_WITH_CYRILLIC(Pattern.compile(".*\\p{InCyrillic}.*")),
	IPV4_DOTTED_QUAD(Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")),
	CHAT_DOMAIN_OR_URL(Pattern.compile("[-a-zA-Zа-яА-Я0-9@:%_+.~#?&/=]{2,256}\\.[a-zA-Z]{2,4}\\b(/[-a-zA-Zа-яА-Я0-9@:%_+~#?&/=]*)?")),
	HTTP_URL_PREFIX(Pattern.compile("^(https?)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|]")),
	ONLINE_SERVER_PLACEHOLDER(Pattern.compile("<online_([^<>]+)>")),
	INVALID_IMAGE_NAME_CHAR(Pattern.compile("[^a-zA-Z0-9а-яА-ЯёЁ\\-_,.]")),
	DURATION_WITH_UNIT(Pattern.compile("^\\d+[smhdwy]$")),
	CART_PLACEHOLDER(Pattern.compile("<([a-z0-9_]+(?::[0-9]+)?)>")),
	PREFIX_TAG(Pattern.compile("<prefix(?=[:/>])", Pattern.CASE_INSENSITIVE)),
	GLOBAL_MESSAGE_TAG(Pattern.compile("<(?:prefix|site_url)(?=[:/>])", Pattern.CASE_INSENSITIVE)),
	PAPI_TAG(Pattern.compile("<papi:([^<>%]+)>")),
	CMI_TITLE_COMMAND(Pattern.compile("(?is)^( */?(?:cmi:)?cmi +titlemsg +(\\S+) +)(.+)$")),
	CMI_TITLE_LITERAL(Pattern.compile("(?!.*-(?:in|keep|out):)[\\p{L}\\p{M}\\p{N}\\p{Zs}\\p{Sc}\\p{So}\\p{Co}_.,!?'’()+:–/\\-]*")),
	COMMAND_ARGUMENT(Pattern.compile("[\\p{L}\\p{N}_:.+/@%&=,\\-]+")),
	AI_HTML_TAG(Pattern.compile("(?i)<(/?)(b|strong|i|em|s|del|u|code|kbd|br)\\s*(/?)>")),
	HTML_ENTITY(Pattern.compile("&(?:#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]+);")),
	BLOCK_SEGMENT_AMOUNT(Pattern.compile("segment_amount=(\\d+)")),
	CONFIG_IDENTIFIER(Pattern.compile("[a-z0-9_-]{1,64}")),
	MINECRAFT_TEXTURE_HASH(Pattern.compile("[0-9a-fA-F]+")),
	MINECRAFT_RELEASE(Pattern.compile("([1-9][0-9]{0,8}\\.(?:0|[1-9][0-9]{0,8}))(?:\\.(?:0|[1-9][0-9]{0,8}))?")),
	HEX_64_LOWERCASE(Pattern.compile("[0-9a-f]{64}")),
	HEX_64(Pattern.compile("[a-fA-F0-9]{64}")),
	NAMESPACED_KEY(Pattern.compile("[a-z0-9._-]+:[a-z0-9/._-]+")),
	CHAT_WEB_LINK(Pattern.compile("(?i)(?<![\\p{L}\\p{N}_@./:-])(?:https?://[a-z0-9][a-z0-9.-]*|[a-z0-9][a-z0-9.-]*\\.(?:[a-z]{2,63}|xn--[a-z0-9-]+))(?::[0-9]{1,5})?(?:[/?#][^\\s<>\"'\\\\]*)?(?![\\p{L}\\p{N}_@-]|[.:][\\p{L}\\p{N}_@/:-])"));

	private static final String HASH_RGB = "#[0-9a-fA-F]{6}";

	@Getter
	private final Pattern value;

	CompiledPattern(Pattern pattern) {
		this.value = pattern;
	}

	// Вернёт true, если есть хоть 1 совпадение с паттерном.
	public boolean find(String input) {
		return this.value.matcher(input).find();
	}

	// Вернёт true, если вся строка совпадает с паттерном.
	public boolean matches(String input) {
		return matcher(input).matches();
	}

	public Matcher matcher(String input) {
		return this.value.matcher(input);
	}

	public static boolean contains(List<String> patterns, String string) {
		return patterns.stream().anyMatch(pattern -> string.toLowerCase().matches(convertToRegex(pattern.toLowerCase())));
	}

	private static String convertToRegex(String pattern) {
		return pattern
				.replace(".", "\\.")
				.replace("*", "\\*")
				.replace("?", "\\?")
				.replace("%", ".*");
	}
}