package net.dehasher.hlib;

import com.google.common.collect.Lists;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import lombok.AccessLevel;
import lombok.Getter;
import net.dehasher.hlib.config.Info;
import net.dehasher.hlib.data.CompiledPattern;
import net.dehasher.hlib.data.Platform;
import net.dehasher.hlib.platform.velocity.HLib;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.MatchResult;

// Строковые сообщения прокси разбираются на сервере получателя.
public class Informer {
	public static final String CHANNEL = "${lib_name_id}:main";
	public static final String MESSAGE_SUBCHANNEL = "message";

	private static class Bukkit {
		private static void requestChat(org.bukkit.command.CommandSender sender, Object message) {
			sender.sendMessage(chatComponent(sender, message, sender instanceof org.bukkit.command.ConsoleCommandSender));
		}

		private static void requestTitle(org.bukkit.entity.Player player, String message, int fadeIn, int stay, int fadeOut) {
			String[] parts = Params.splitTitle(message);
			if (parts.length == 0) return;
			player.showTitle(Title.title(Color.componentFor(player, parts[0]), Color.componentFor(player, parts[1]), Params.times(fadeIn, stay, fadeOut)));
		}

		private static void requestActionBar(org.bukkit.entity.Player player, Object message) {
			player.sendActionBar(message instanceof Component text ? text : Color.componentFor(player, String.valueOf(message)));
		}

		@SuppressWarnings("UnstableApiUsage")
		private static void console(Object message) {
			org.bukkit.Bukkit.getLogger().info(consoleText(message));
		}

		private static void broadcast(Object message) {
			org.bukkit.Bukkit.getOnlinePlayers().forEach(player -> requestChat(player, message));
		}


	}

	private static class Velocity {
		private static final int MAX_MESSAGE_BYTES = 32_766;

		@Getter(AccessLevel.PRIVATE)
		private static final Logger logger = LoggerFactory.getLogger(Informer.class.getSimpleName());

		private static void requestChat(com.velocitypowered.api.command.CommandSource source, Object message) {
			if (!(message instanceof Component) && source instanceof com.velocitypowered.api.proxy.Player player && player.isActive() && forwardChat(player, message)) return;
			source.sendMessage(chatComponent(source, message, source instanceof com.velocitypowered.api.proxy.ConsoleCommandSource));
		}

		private static boolean forwardChat(com.velocitypowered.api.proxy.Player player, Object message) {
			com.velocitypowered.api.proxy.ServerConnection server = player.getCurrentServer().orElse(null);
			if (server == null) return false;
			Color.Template template = (message instanceof Color.Template bound ? bound : new Color.Template(String.valueOf(message), Map.of())).forTransport();
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			try (DataOutputStream output = new DataOutputStream(bytes)) {
				output.writeUTF(MESSAGE_SUBCHANNEL);
				if (!writeChatField(output, template.text())) return false;
				if (template.hasBindings() && !writeChatField(output, template.encodeBindings())) return false;
			} catch (IOException _) {
				return false;
			}
			try {
				return server.sendPluginMessage(HLib.getChannelIdentifier(), bytes.toByteArray());
			} catch (IllegalStateException _) {
				return false;
			}
		}

		@SuppressWarnings("BooleanMethodIsAlwaysInverted")
		private static boolean writeChatField(DataOutputStream output, String value) throws IOException {
			if (value.length() > MAX_MESSAGE_BYTES - output.size() - Short.BYTES) return false;
			output.writeUTF(value);
			return output.size() <= MAX_MESSAGE_BYTES;
		}

		private static void requestTitle(com.velocitypowered.api.proxy.Player player, String message, int fadeIn, int stay, int fadeOut) {
			String[] parts = Params.splitTitle(message);
			if (parts.length == 0) return;
			player.showTitle(Title.title(Color.component(parts[0]), Color.component(parts[1]), Params.times(fadeIn, stay, fadeOut)));
		}

		private static void requestActionBar(com.velocitypowered.api.proxy.Player player, Object message) {
			player.sendActionBar(message instanceof Component text ? text : Color.component(String.valueOf(message)));
		}

		private static void console(Object message) {
			getLogger().info(consoleText(message));
		}

		private static void broadcast(Object message) {
			HLib.getProxy().getAllPlayers().forEach(player -> requestChat(player, message));
		}
	}

	private static class Params {
		private static String[] splitTitle(String message) {
			if (message == null || message.isEmpty()) return new String[0];
			String[] parts = message.split("\n", 2);
			if (parts.length == 1) return new String[]{parts[0], ""};
			return parts;
		}

		private static Title.Times times(int fadeIn, int stay, int fadeOut) {
			return Title.Times.times(Duration.ofMillis(fadeIn * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(fadeOut * 50L));
		}
	}

	private static Component chatComponent(Object recipient, Object message, boolean console) {
		Component text;
		if (message instanceof Component component) text = component;
		else if (message instanceof Color.Template template) text = console ? template.componentFor(recipient, Placeholder.unparsed("prefix", "")) : template.componentFor(recipient);
		else text = recipient == null ? Color.component(String.valueOf(message), Placeholder.unparsed("prefix", "")) : Color.componentFor(recipient, String.valueOf(message));
		return console ? text : ChatLinks.link(text);
	}

	private record ChatLink(int start, int end, Style style) {
		@SuppressWarnings("HttpUrlsUsage")
		private static ChatLink from(MatchResult match) {
			String value = trimPunctuation(match.group());
			String url = value.regionMatches(true, 0, "http://", 0, 7) || value.regionMatches(true, 0, "https://", 0, 8) ? value : "https://" + value;
			try {
				URI uri = URI.create(url);
				if (uri.getHost() == null || uri.getHost().length() > 253 || uri.getPort() > 65_535) return null;
				Style style = MiniMessage.miniMessage().deserialize("<click:open_url:'<url>'><label></click>",
						Color.interactionValue("url", url), Placeholder.unparsed("label", value)).style();
				return new ChatLink(match.start(), match.start() + value.length(), style);
			} catch (IllegalArgumentException _) {
				return null;
			}
		}

		private static String trimPunctuation(String value) {
			int[] balance = new int[3];
			value.chars().forEach(character -> {
				int opening = "([{".indexOf(character);
				int closing = ")]}".indexOf(character);
				if (opening >= 0) balance[opening]++;
				if (closing >= 0) balance[closing]--;
			});
			int end = value.length();
			while (end > 0) {
				char last = value.charAt(end - 1);
				if (".,!?;:".indexOf(last) < 0) {
					int closing = ")]}".indexOf(last);
					if (closing < 0 || balance[closing] >= 0) break;
					balance[closing]++;
				}
				end--;
			}
			return value.substring(0, end);
		}
	}

	private static final class ChatLinks {
		private final List<ChatLink> links;
		private int offset;
		private int index;

		private ChatLinks(List<ChatLink> links) {
			this.links = links;
		}

		private static Component link(Component component) {
			StringBuilder text = new StringBuilder();
			collect(component, text);
			List<ChatLink> links = CompiledPattern.CHAT_WEB_LINK.matcher(text.toString()).results().map(ChatLink::from).filter(Objects::nonNull).toList();
			return links.isEmpty() ? component : new ChatLinks(links).apply(component);
		}

		private static void collect(Component component, StringBuilder text) {
			if (component.clickEvent() != null) {
				text.append('\n');
				return;
			}
			if (component instanceof TextComponent content) text.append(content.content());
			else text.append('\n');
			component.children().forEach(child -> collect(child, text));
		}

		private Component apply(Component component) {
			if (component.clickEvent() != null) {
				offset++;
				return component;
			}
			List<Component> children = Lists.newArrayList();
			Component result = component;
			if (component instanceof TextComponent text) {
				int start = offset;
				int end = start + text.content().length();
				int position = start;
				while (index < links.size() && links.get(index).start() < end) {
					ChatLink link = links.get(index);
					if (link.end() <= position) {
						index++;
						continue;
					}
					int from = Math.max(position, link.start());
					int to = Math.min(end, link.end());
					if (position < from) children.add(Component.text(text.content().substring(position - start, from - start)));
					children.add(Component.text(text.content().substring(from - start, to - start), link.style()));
					position = to;
					if (link.end() <= end) index++;
					else break;
				}
				if (!children.isEmpty()) {
					if (position < end) children.add(Component.text(text.content().substring(position - start)));
					result = text.content("");
				}
				offset = end;
			} else offset++;
			component.children().forEach(child -> children.add(apply(child)));
			return result.children(children);
		}
	}

	private static String consoleText(Object message) {
		return Color.plain(chatComponent(null, message, true));
	}

	public static void send(Object... objects) {
		switch (objects.length) {
			case 1:
				switch (Platform.get()) {
					case BUKKIT -> Bukkit.console(objects[0]);
					case VELOCITY -> Velocity.console(objects[0]);
				}
				break;
			case 2:
				Object player  = objects[0];
				Object message = objects[1];
				switch (Platform.get()) {
					case BUKKIT:
						if (player instanceof org.bukkit.command.CommandSender) {
							Bukkit.requestChat((org.bukkit.command.CommandSender) player, message);
						}
						break;
					case VELOCITY:
						if (player instanceof com.velocitypowered.api.command.CommandSource) {
							Velocity.requestChat((com.velocitypowered.api.command.CommandSource) player, message);
						}
						break;
				}
				break;
			default:
				throw new IllegalArgumentException();
		}
	}

	public static void broadcast(Object message) {
		switch (Platform.get()) {
			case BUKKIT -> Bukkit.broadcast(message);
			case VELOCITY -> Velocity.broadcast(message);
		}
	}

	public static void sendTitle(Object... objects) {
		if (objects.length < 2 || objects.length > 5) throw new IllegalArgumentException();

		Object player  = objects[0];
		Object message = objects[1];

		int fadeIn     = objects.length == 5 ? (int) objects[2] : 20;
		int stay       = objects.length == 5 ? (int) objects[3] : 100;
		int fadeOut    = objects.length == 5 ? (int) objects[4] : 20;

		switch (Platform.get()) {
			case BUKKIT:
				if (player instanceof org.bukkit.entity.Player) {
					Bukkit.requestTitle((org.bukkit.entity.Player) player, String.valueOf(message), fadeIn, stay, fadeOut);
				}
				break;
			case VELOCITY:
				if (player instanceof com.velocitypowered.api.proxy.Player) {
					Velocity.requestTitle((com.velocitypowered.api.proxy.Player) player, String.valueOf(message), fadeIn, stay, fadeOut);
				}
				break;
		}
	}

	public static void sendActionBar(Object... objects) {
		if (objects.length != 2) throw new IllegalArgumentException();
		Object player  = objects[0];
		Object message = objects[1];
		switch (Platform.get()) {
			case BUKKIT:
				if (player instanceof org.bukkit.entity.Player) {
					Bukkit.requestActionBar((org.bukkit.entity.Player) player, message);
				}
				break;
			case VELOCITY:
				if (player instanceof com.velocitypowered.api.proxy.Player) {
					Velocity.requestActionBar((com.velocitypowered.api.proxy.Player) player, message);
				}
				break;
		}
	}

	public static class BossBar {
		public enum Color {
			PINK,
			BLUE,
			RED,
			GREEN,
			YELLOW,
			PURPLE,
			WHITE
		}

		@Getter
		public enum Style {
			SOLID("SOLID", "PROGRESS"),
			SPLIT_6("SEGMENTED_6", "NOTCHED_6"),
			SPLIT_10("SEGMENTED_10", "NOTCHED_10"),
			SPLIT_12("SEGMENTED_12", "NOTCHED_12"),
			SPLIT_20("SEGMENTED_20", "NOTCHED_20");

			private final String bukkit;
			private final String velocity;

			Style(String bukkit, String velocity) {
				this.bukkit = bukkit;
				this.velocity = velocity;
			}
		}

		public static org.bukkit.boss.BossBar createBukkit(String title, BossBar.Color color, BossBar.Style style, double progress) {
			String rendered = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.builder().character('§').hexColors()
					.useUnusualXRepeatedCharacterHexFormat().build().serialize(net.dehasher.hlib.Color.componentFor(null, title));
			org.bukkit.boss.BossBar bar = org.bukkit.Bukkit.createBossBar(rendered, org.bukkit.boss.BarColor.valueOf(color.name()), org.bukkit.boss.BarStyle.valueOf(style.getBukkit()));
			bar.setProgress(progress);
			return bar;
		}

		public static net.kyori.adventure.bossbar.BossBar createVelocity(String title, BossBar.Color color, BossBar.Style style, double progress) {
			return net.kyori.adventure.bossbar.BossBar.bossBar(net.dehasher.hlib.Color.component(title), (float) progress, net.kyori.adventure.bossbar.BossBar.Color.valueOf(color.name()), net.kyori.adventure.bossbar.BossBar.Overlay.valueOf(style.getVelocity()));
		}
	}

	public static String url(String link) {
		return url(link, (byte[]) null, HttpMethod.GET, 3);
	}

	public static String url(String link, Map<String, String> headers) {
		return url(link, (byte[]) null, HttpMethod.GET, 3, headers);
	}

	@SuppressWarnings("UnusedReturnValue")
	public static String url(String link, Map<String, String> params, HttpMethod httpMethod) {
		return url(link, params, httpMethod, 3);
	}

	public static String url(String link, Map<String, String> params, HttpMethod httpMethod, Map<String, String> headers) {
		return url(link, params, httpMethod, 3, headers);
	}

	public static String url(String link, String json, HttpMethod httpMethod) {
		return url(link, json, httpMethod, 3);
	}

	public static String url(String link, String json, HttpMethod httpMethod, Map<String, String> headers) {
		return url(link, json, httpMethod, 3, headers);
	}

	public static String url(String link, Map<String, String> params, HttpMethod httpMethod, int timeout) {
		return url(link, params, httpMethod, timeout, null);
	}

	public static String url(String link, Map<String, String> params, HttpMethod httpMethod, int timeout, Map<String, String> headers) {
		return url(link, params != null ? Tools.httpBuildQuery(params).getBytes(StandardCharsets.UTF_8) : null, httpMethod, timeout, headers);
	}

	public static String url(String link, String json, HttpMethod httpMethod, int timeout) {
		return url(link, json, httpMethod, timeout, null);
	}

	public static String url(String link, String json, HttpMethod httpMethod, int timeout, Map<String, String> headers) {
		return url(link, json != null ? json.getBytes(StandardCharsets.UTF_8) : null, httpMethod, timeout, headers);
	}

	public static String url(String link, byte[] bytes, HttpMethod httpMethod, int timeout) {
		return url(link, bytes, httpMethod, timeout, null);
	}

	@SuppressWarnings("DuplicatedCode")
	public static String url(String link, byte[] bytes, HttpMethod httpMethod, int timeout, Map<String, String> headers) {
		try {
			link = Tools.replacePlaceholders(link);

			HttpURLConnection connection = (HttpURLConnection) URI.create(link).toURL().openConnection();
			connection.setConnectTimeout(timeout * 1000);
			connection.setReadTimeout(timeout * 1000);
			connection.setRequestMethod(httpMethod == HttpMethod.JSON ? HttpMethod.POST.name() : httpMethod.name());
			connection.setRequestProperty("User-Agent", "Chrome");
			if (bytes != null && httpMethod == HttpMethod.JSON) connection.setRequestProperty("Content-Type", "application/json");
			applyHeaders(connection, link, headers);
			if (bytes != null) {
				connection.setDoOutput(true);
				try (OutputStream os = connection.getOutputStream()) {
					os.write(bytes);
				}
			}

			InputStream inputStream = connection.getResponseCode() >= 400 ? connection.getErrorStream() : connection.getInputStream();
			if (inputStream == null) return "";

			try (InputStream stream = inputStream) {
				return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
			}
		} catch (Throwable t) {
			t.printStackTrace();
		}
		return "";
	}

	public static Map<String, List<String>> head(String link) {
		return head(link, 3);
	}

	public static Map<String, List<String>> head(String link, Map<String, String> headers) {
		return head(link, 3, headers);
	}

	public static Map<String, List<String>> head(String link, int timeout) {
		return head(link, timeout, null);
	}

	@SuppressWarnings("DuplicatedCode")
	public static Map<String, List<String>> head(String link, int timeout, Map<String, String> headers) {
		try {
			link = Tools.replacePlaceholders(link);

			HttpURLConnection connection = (HttpURLConnection) URI.create(link).toURL().openConnection();
			connection.setConnectTimeout(timeout * 1000);
			connection.setReadTimeout(timeout * 1000);
			connection.setRequestMethod(HttpMethod.HEAD.name());
			connection.setRequestProperty("User-Agent", "Chrome");
			applyHeaders(connection, link, headers);

			int code = connection.getResponseCode();
			if (code >= 400) return null;
			return connection.getHeaderFields();
		} catch (Throwable t) {
			t.printStackTrace();
		}
		return null;
	}

	private static void applyHeaders(HttpURLConnection connection, String link, Map<String, String> headers) {
		String json = Info.headers;
		if (json != null && !json.isBlank()) {
			try {
				JsonObject urls = Tools.getGson().fromJson(json, JsonObject.class);
				JsonElement configuredHeaders = urls != null ? urls.get(link) : null;
				if (configuredHeaders != null && configuredHeaders.isJsonObject()) {
					configuredHeaders.getAsJsonObject().entrySet().forEach(entry -> {
						JsonElement value = entry.getValue();
						if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return;
						connection.setRequestProperty(entry.getKey(), value.getAsString());
					});
				}
			} catch (JsonParseException | IllegalArgumentException _) {
				send("Invalid HTTP headers configuration in info.yml.");
			}
		}
		if (headers != null) headers.forEach(connection::setRequestProperty);
	}

	public enum HttpMethod { GET, POST, JSON, HEAD }
}