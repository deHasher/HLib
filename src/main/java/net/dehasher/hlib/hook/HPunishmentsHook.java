package net.dehasher.hlib.hook;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

public final class HPunishmentsHook {
	@Getter(AccessLevel.PRIVATE)
	@Setter(AccessLevel.PRIVATE)
	private static volatile Provider provider;

	private HPunishmentsHook() {}

	public enum Type {
		BAN, MUTE, WARN
	}

	public record Entry(long id, Type type, Integer playerId, String name, String ip, String executor, String reason, long start, long end, boolean silent, String removedBy, String removalReason, long removedAt) {}

	@FunctionalInterface
	public interface Provider {
		Entry get(Type type, String name, String ip);
	}

	public static void register(Provider provider) {
		if (getProvider() != null) throw new IllegalStateException("A punishment provider is already registered");
		setProvider(Objects.requireNonNull(provider));
		refresh();
	}

	public static void unregister(Provider provider) {
		if (provider == null || provider != getProvider()) return;
		setProvider(null);
		refresh();
	}

	public static Entry get(Type type, String name, String ip) {
		Provider current = getProvider();
		return current == null ? null : current.get(type, name, ip);
	}

	public static boolean isPlayerMuted(String name, String ip) {
		return get(Type.MUTE, name, ip) != null;
	}

	public static void publish(Entry entry, boolean added) {
		Bukkit.getPluginManager().callEvent(new PunishmentEvent(Objects.requireNonNull(entry), added));
	}

	public static void refresh() {
		Bukkit.getPluginManager().callEvent(new RefreshEvent());
	}

	@Getter
	public static final class PunishmentEvent extends Event {
		@Getter
		private static final HandlerList handlerList = new HandlerList();
		private final Entry entry;
		private final boolean added;

		private PunishmentEvent(Entry entry, boolean added) {
			this.entry = entry;
			this.added = added;
		}

		@Override
		public @NonNull HandlerList getHandlers() {
			return getHandlerList();
		}
	}

	public static final class RefreshEvent extends Event {
		@Getter
		private static final HandlerList handlerList = new HandlerList();

		private RefreshEvent() {}

		@Override
		public @NonNull HandlerList getHandlers() {
			return getHandlerList();
		}
	}
}