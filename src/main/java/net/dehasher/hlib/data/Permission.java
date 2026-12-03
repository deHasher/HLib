package net.dehasher.hlib.data;

import lombok.Getter;
import net.dehasher.hlib.api.PermissionNode;

@Getter
public enum Permission implements PermissionNode {
	HLIB_BYPASS_COOLDOWN_COMMAND(false), // Позволяет отправлять команды без задержки.
	HLIB_BYPASS_LIMIT_COMMAND(false), // Позволяет отправлять команды без лимита.
	CMI_COMMAND_WALKSPEED(false), // Позволяет использовать настроенную скорость ходьбы CMI.
	CMI_COMMAND_FLYSPEED(false); // Позволяет использовать настроенную скорость полёта CMI.

	private final String value;
	private final boolean isAdminSkip;

	Permission(boolean isAdminSkip) {
		this.value = this.name().toLowerCase().replace("_", ".");
		this.isAdminSkip = isAdminSkip;
	}
}