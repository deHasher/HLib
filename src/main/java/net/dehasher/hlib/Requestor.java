package net.dehasher.hlib;

import lombok.AccessLevel;
import lombok.Getter;
import net.dehasher.hlib.api.CooldownKey;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// Надстройка над Cooldowner'ом, после завершения кулдауна выполняется произвольный код.
@Getter
public class Requestor {
	private final String target;
	private final String sender;
	private final long time;
	private final TimeUnit timeUnit;
	private final int task;
	private final String key;
	private final CooldownKey type;
	private final Runnable runnable;
	@Getter(AccessLevel.PRIVATE)
	private static final Map<String, Requestor> requests = new ConcurrentHashMap<>();

	// sender   - Тот, кто пригласил.
	// target   - Тот, кого пригласили.
	// runnable - Код, который будет выполнен, если запрос будет проигнорирован.
	private Requestor(String key, String sender, String target, CooldownKey type, long time, TimeUnit timeUnit, Runnable runnable) {
		this.sender   = sender;
		this.target   = target;
		this.time     = time;
		this.timeUnit = timeUnit;
		this.type     = type;
		this.runnable = runnable;
		this.key      = key;
		Cooldowner.start(key, type, time, timeUnit);
		long tickNanos = TimeUnit.MILLISECONDS.toNanos(50);
		long duration = timeUnit.toNanos(time);
		long ticks = duration / tickNanos + (duration % tickNanos > 0 ? 1 : 0);
		this.task = Scheduler.doAsyncLaterWithId(() -> {
			if (getRequests().remove(key, this)) runnable.run();
		}, ticks);
	}

	private static String getKey(String sender, String target, CooldownKey type) {
		return Cooldowner.key(sender, target, type.name());
	}

	public void accept() {
		if (getRequests().remove(getKey(), this)) Scheduler.stop(getTask());
	}

	public void cancel() {
		if (!getRequests().remove(getKey(), this)) return;
		Scheduler.stop(getTask());
		Scheduler.doAsync(getRunnable());
	}

	public static Requestor createRequest(Player sender, Player target, CooldownKey type, long time, TimeUnit timeUnit, Runnable runnable) {
		return createRequest(sender.getName(), target.getName(), type, time, timeUnit, runnable);
	}

	public static Requestor createRequest(String sender, String target, CooldownKey type, long time, TimeUnit timeUnit, Runnable runnable) {
		return getRequests().computeIfAbsent(getKey(sender, target, type), key -> new Requestor(key, sender, target, type, time, timeUnit, runnable));
	}

	public static Requestor getRequest(Player sender, Player target, CooldownKey type) throws NullPointerException {
		return getRequest(sender.getName(), target.getName(), type);
	}

	public static Requestor getRequest(String sender, String target, CooldownKey type) throws NullPointerException {
		return getRequests().get(getKey(sender, target, type));
	}

	public static Set<Requestor> getRequests(CooldownKey type) {
		return getRequests().values()
				.stream()
				.filter(request -> request.getType() == type)
				.collect(Collectors.toSet());
	}
}