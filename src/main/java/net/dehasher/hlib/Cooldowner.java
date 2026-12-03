package net.dehasher.hlib;

import lombok.AccessLevel;
import lombok.Getter;
import net.dehasher.hlib.api.CooldownKey;
import net.dehasher.hlib.data.Table;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class Cooldowner {
	@Getter(AccessLevel.PRIVATE)
	private static final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

	// Создаём кулдаун.
	public static void start(String name, CooldownKey type, long time) {
		start(name, type, time, TimeUnit.SECONDS);
	}

	// Создаём кулдаун.
	public static void start(String name, CooldownKey type, long time, TimeUnit timeUnit) {
		String key   = key(name, type);
		long addTime = timeUnit.toMillis(time);
		long endTime = System.currentTimeMillis() + addTime;
		getCooldowns().put(key, endTime);
		if (!type.isStrict()) return;
		Scheduler.doAsync(() -> {
			if (Tools.getMySQL() == null) throw new RuntimeException("MySQL has not been initialized");
			Tools.getMySQL().query("INSERT IGNORE INTO hlib_cooldown (cooldown_id, server_id, until) VALUES (?, ?, ?)")
					.setArgs(key, Tools.getServerID(), DateTimeFormatter.DATE_TIME.format(new Date(endTime)))
					.execute();
		});
	}

	// Убираем кулдаун.
	public static void remove(String name, CooldownKey type) {
		if (name == null || type == null) return;
		String key = key(name, type);
		getCooldowns().remove(key);
		if (!type.isStrict()) return;
		Scheduler.doAsync(() -> {
			if (Tools.getMySQL() == null) throw new RuntimeException("MySQL has not been initialized");
			Tools.getMySQL().query("DELETE FROM hlib_cooldown WHERE cooldown_id = ? AND server_id = ?")
					.setArgs(key, Tools.getServerID())
					.execute();
		});
	}

	// Подгружаем базу данных.
	public static void initMySQL() {
		Scheduler.doAsync(() -> {
			if (Tools.getMySQL() == null) throw new RuntimeException("MySQL has not been initialized");
			Tools.getMySQL().query(Table.COOLDOWN)
					.execute();
			Tools.getMySQL().query("DELETE FROM hlib_cooldown WHERE until < NOW()")
					.execute();
			Tools.getMySQL().query("SELECT * FROM hlib_cooldown WHERE until > NOW() AND server_id = ?")
					.setArgs(Tools.getServerID())
					.setResult(resultSet -> {
						while (resultSet.next()) getCooldowns().put(resultSet.getString("cooldown_id"), resultSet.getTimestamp("until").getTime());
					})
					.execute();
		});
	}

	// Проверяем существует ли кулдаун.
	public static boolean inCooldown(String name, CooldownKey type) {
		return getTimeLeft(name, type, TimeUnit.MILLISECONDS) > 0;
	}

	// Получаем оставшееся время кулдауна.
	public static long getTimeLeft(String name, CooldownKey type) {
		return getTimeLeft(name, type, TimeUnit.SECONDS);
	}

	// Получаем оставшееся время кулдауна.
	public static long getTimeLeft(String name, CooldownKey type, TimeUnit timeUnit) {
		Long endTime = getCooldowns().get(key(name, type));
		if (endTime == null) return 0;
		long now = System.currentTimeMillis();
		long timeLeft = endTime - now;
		if (timeLeft > 0) return timeUnit.convert(timeLeft, TimeUnit.MILLISECONDS);
		remove(name, type);
		return 0;
	}

	// Создаём уникальный ключ. (если нужно указать более одного элемента ключа)
	private static String key(String name, CooldownKey type) {
		return key(name, type.name());
	}

	// Создаём уникальный ключ. (если нужно указать более одного элемента ключа)
	public static String key(String... part) {
		return Tools.join(Tools.getLineSeparator(), List.of(part));
	}

}