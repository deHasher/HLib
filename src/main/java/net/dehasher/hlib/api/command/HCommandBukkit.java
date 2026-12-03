package net.dehasher.hlib.api.command;

import lombok.Getter;
import lombok.Setter;
import net.dehasher.hlib.*;
import net.dehasher.hlib.config.Info;
import net.dehasher.hlib.controller.StorageController;
import net.dehasher.hlib.data.Cooldown;
import net.dehasher.hlib.data.Permission;
import net.dehasher.hlib.api.PermissionNode;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Getter
@Setter
public abstract class HCommandBukkit extends BukkitCommand {
	private String commandName;
	private final PermissionNode permissionNode;
	private int cooldown;
	private int limit;
	private final Map<String, Integer> count = new ConcurrentHashMap<>();
	@Getter
	private static Set<HCommandBukkit> registeredCommands = ConcurrentHashMap.newKeySet();

	protected HCommandBukkit(PermissionNode permission, String name, List<String> aliases, int cooldown, int limit) {
		Objects.requireNonNull(permission, "permission");
		super(name);
		setCommandName(name);
		this.permissionNode = permission;
		super.setPermission(permission.getValue());

		Set<String> rus = ConcurrentHashMap.newKeySet();
		if (!aliases.isEmpty()) rus = aliases.stream()
				.filter(alias -> !Tools.isCyrillic(alias))
				.map(Translator::toRussianKeymap)
				.collect(Collectors.toSet());
		rus.add(Translator.toRussianKeymap(name));

		aliases.addAll(rus);
		setAliases(aliases
				.stream()
				.map(String::toLowerCase)
				.collect(Collectors.toList()));

		setCooldown(cooldown);
		setLimit(limit);

		getRegisteredCommands().add(this);
	}

	@Override
	public final void setPermission(@Nullable String permission) {
		if (!getPermissionNode().getValue().equals(permission)) throw new IllegalArgumentException("Command permission is fixed by PermissionNode");
		super.setPermission(permission);
	}

	@SuppressWarnings("DuplicatedCode")
	@Override
	public final boolean execute(@NonNull CommandSender sender, @NonNull String alias, String @NonNull [] arguments) {
		String key = getSenderName(sender);
		getCount().putIfAbsent(key, 0);
		int count = getCount().get(key);

		if (!Tools.isPerm(sender, getPermissionNode())) {
			Informer.send(sender, StorageController.getNoPermMessage());
			return false;
		}

		if (isPlayer(sender)) {
			if (Cooldowner.inCooldown(Cooldowner.key(key, getPermission()), Cooldown.SYSTEM_COMMAND) && !Tools.isPerm(sender, Permission.HLIB_BYPASS_COOLDOWN_COMMAND)) {
				String time = DateTimeFormatter.format(Cooldowner.getTimeLeft(Cooldowner.key(key, getPermission()), Cooldown.SYSTEM_COMMAND));
				Informer.send(sender, Color.componentFor(sender, StorageController.getCommandCooldownMessage(), Placeholder.component("time", Color.component(time))));
				return false;
			}

			if (getLimit() > 0 && count >= getLimit() && !Tools.isPerm(sender, Permission.HLIB_BYPASS_LIMIT_COMMAND)) {
				Informer.send(sender, StorageController.getCommandLimitMessage());
				return false;
			}
		}

		boolean result = run(sender, alias, arguments);
		if (result) {
			if (getLimit() > 0) getCount().merge(key, 1, Integer::sum);
			if (getCooldown() > 0 && !Tools.isPerm(sender, Permission.HLIB_BYPASS_COOLDOWN_COMMAND)) {
				Cooldowner.start(Cooldowner.key(key, getPermission()), Cooldown.SYSTEM_COMMAND, getCooldown());
			}
		}

		return result;
	}

	public boolean canExecute(CommandSender sender, String alias, String[] arguments) {
		return true;
	}

	protected abstract boolean run(CommandSender sender, String alias, String[] arguments);
	protected abstract List<String> tab(CommandSender sender, String alias, String[] arguments);

	@Override
	public @NonNull List<String> tabComplete(@NonNull CommandSender sender, @NonNull String alias, String @NonNull [] arguments) throws IllegalArgumentException {
		return tab(sender, alias, arguments);
	}

	protected boolean isPlayer(CommandSender sender) {
		return sender instanceof Player;
	}

	protected String getSenderName(CommandSender sender) {
		return sender instanceof Player ? sender.getName() : Info.consoleName;
	}
}