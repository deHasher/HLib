package net.dehasher.hlib.controller;

import lombok.Getter;
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Tools;
import net.dehasher.hlib.config.Info;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import java.util.concurrent.ConcurrentHashMap;

public class APINotificationController {
	@Getter
	private final Type type;
	@Getter
	private String message = "";

	public static APINotificationController create(Type type) {
		return new APINotificationController(type);
	}

	public APINotificationController(Type type) {
		this.type = type;
	}

	public static String render(String template, TagResolver... tags) {
		TagResolver resolver = TagResolver.builder()
				.resolver(Placeholder.unparsed("name", Info.Server.name))
				.resolver(Placeholder.unparsed("id", String.valueOf(Info.Server.id)))
				.resolvers(tags).build();
		return Color.plain(Color.component(template, resolver));
	}

	public APINotificationController setMessage(String template, TagResolver... tags) {
		return setText(render(template, tags));
	}

	public APINotificationController setText(String message) {
		this.message = message;
		return this;
	}

	public void send() {
		if (getMessage().isEmpty()) return;

		ConcurrentHashMap<String, String> data = new ConcurrentHashMap<>();
		data.put("msg", getMessage() +
				(Tools.isDevMode() && (getType() == Type.ON_ENABLE || getType() == Type.ON_DISABLE) ? " (dev)" : ""));
		data.put("type", getType().name().toLowerCase().replace("_", "-"));
		Informer.url(Info.ApiNotifications.url, data, Informer.HttpMethod.POST, 180);
	}

	public enum Type {
		ON_DANGEROUS_PERMISSIONS,
		ON_ENABLE,
		ON_DISABLE,
		ON_PUNISHMENT,
		ON_THROWN,
		IS_WHITELIST_ENABLED,
		OTHER
	}
}