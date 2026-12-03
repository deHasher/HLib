package net.dehasher.hlib.data;

import lombok.Getter;
import net.dehasher.hlib.api.CooldownKey;

// Типы задержек.
@Getter
public enum Cooldown implements CooldownKey {
	SYSTEM_COMMAND(false), // Задержка повторного выполнения команды.
	HLIB_PERFORMANCE(false); // Время ожидания обновления метрик сервера.

	private final boolean strict;

	Cooldown(boolean strict) {
		this.strict = strict;
	}
}