package net.dehasher.hlib;

import lombok.AccessLevel;
import lombok.Getter;
import net.dehasher.hlib.hook.PlaceholderAPIHook;
import net.dehasher.hlib.platform.bukkit.HLib;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class Menu implements InventoryHolder {
	@Getter
	private final Plugin owner;
	@Getter
	private final Player player;
	@Getter
	private final Inventory inventory;
	private final Button[] buttons;
	private Button background;
	private Consumer<InventoryCloseEvent.Reason> closeAction;
	private State state = State.NEW;
	private boolean pending;
	private boolean buttonsEnabled = true;
	@Getter(AccessLevel.PACKAGE)
	private EventPriority clickPriority = EventPriority.HIGHEST;
	@Getter(AccessLevel.PACKAGE)
	private boolean cancelledClicksAccepted;
	@Getter(AccessLevel.PACKAGE)
	private boolean playerInventoryDragAllowed;
	private boolean reopenable;
	private long clickGeneration;

	public static Menu create(Plugin owner, Player player, int rows, String title) {
		requireMainThread();
		String text = PlaceholderAPIHook.setPlaceholders(player, Objects.requireNonNull(title, "title"));
		return create(owner, player, rows, Colors.setComponent(text));
	}

	public static Menu create(Plugin owner, Player player, int rows, Component title) {
		return new Menu(owner, player, rows, title);
	}

	private Menu(Plugin owner, Player player, int rows, Component title) {
		requireMainThread();
		if (rows < 1 || rows > 6) throw new IllegalArgumentException("Menu rows must be between 1 and 6");
		this.owner = Objects.requireNonNull(owner, "owner");
		this.player = Objects.requireNonNull(player, "player");
		buttons = new Button[rows * 9];
		inventory = Bukkit.createInventory(this, buttons.length, Objects.requireNonNull(title, "title"));
	}

	static void requireMainThread() {
		if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Menus require the main server thread");
	}

	public Menu item(int slot, ItemBuilder icon) {
		requireMainThread();
		return item(slot, icon.build(player));
	}

	public Menu item(int slot, ItemStack icon) {
		return set(slot, Objects.requireNonNull(icon, "icon"), null);
	}

	public Menu item(Collection<Integer> slots, ItemBuilder icon) {
		requireMainThread();
		return item(slots, icon.build(player));
	}

	public Menu item(Collection<Integer> slots, ItemStack icon) {
		return set(slots, Objects.requireNonNull(icon, "icon"), null);
	}

	public Menu button(int slot, ItemBuilder icon, Consumer<Click> action, ClickType... types) {
		requireMainThread();
		return button(slot, icon.build(player), action, types);
	}

	public Menu button(int slot, ItemStack icon, Consumer<Click> action, ClickType... types) {
		return set(slot, icon, binding(icon, action, types));
	}

	public Menu button(Collection<Integer> slots, ItemBuilder icon, Consumer<Click> action, ClickType... types) {
		requireMainThread();
		return button(slots, icon.build(player), action, types);
	}

	public Menu button(Collection<Integer> slots, ItemStack icon, Consumer<Click> action, ClickType... types) {
		return set(slots, icon, binding(icon, action, types));
	}

	private Button binding(ItemStack icon, Consumer<Click> action, ClickType[] types) {
		requireMainThread();
		if (icon.isEmpty()) throw new IllegalArgumentException("A button needs a visible item");
		return binding(action, types);
	}

	private static Button binding(Consumer<Click> action, ClickType[] types) {
		Set<ClickType> clicks = types.length == 0 ? Set.of(ClickType.LEFT) : Set.of(types);
		return new Button(clicks, Objects.requireNonNull(action, "action"));
	}

	public Menu clear(int slot) {
		return set(slot, null, null);
	}

	public Menu onClick(int slot, Consumer<Click> action, ClickType... types) {
		requireMainThread();
		buttons[Objects.checkIndex(slot, buttons.length)] = binding(action, types);
		return this;
	}

	public Menu onClick(Collection<Integer> slots, Consumer<Click> action, ClickType... types) {
		requireMainThread();
		Button button = binding(action, types);
		positions(slots).forEach(slot -> buttons[slot] = button);
		return this;
	}

	public Menu onBackgroundClick(Consumer<Click> action, ClickType... types) {
		requireMainThread();
		background = binding(action, types);
		return this;
	}

	private Button buttonAt(int slot) {
		return buttons[slot] == null ? background : buttons[slot];
	}

	private List<Integer> positions(Collection<Integer> slots) {
		List<Integer> positions = List.copyOf(slots);
		positions.forEach(slot -> Objects.checkIndex(slot, buttons.length));
		return positions;
	}

	private Menu set(Collection<Integer> slots, ItemStack icon, Button button) {
		requireMainThread();
		positions(slots).forEach(slot -> set(slot, icon, button));
		return this;
	}

	private Menu set(int slot, ItemStack icon, Button button) {
		requireMainThread();
		Objects.checkIndex(slot, buttons.length);
		inventory.setItem(slot, icon == null ? null : icon.clone());
		buttons[slot] = button;
		return this;
	}

	public <T> MenuPage<T> pagination(List<T> entries, List<Integer> slots, BiConsumer<Integer, T> draw) {
		requireMainThread();
		return new MenuPage<>(this, entries, slots, draw);
	}

	public Menu onClose(Consumer<InventoryCloseEvent.Reason> action) {
		requireMainThread();
		closeAction = Objects.requireNonNull(action, "action");
		return this;
	}

	public Menu earlyClicks() {
		requireMainThread();
		clickPriority = EventPriority.LOWEST;
		return this;
	}

	public Menu normalClicks() {
		requireMainThread();
		clickPriority = EventPriority.NORMAL;
		return this;
	}

	public Menu acceptCancelledClicks() {
		requireMainThread();
		cancelledClicksAccepted = true;
		return this;
	}

	public Menu setButtonsEnabled(boolean enabled) {
		requireMainThread();
		buttonsEnabled = enabled;
		if (!enabled && pending) {
			clickGeneration++;
			pending = false;
		}
		return this;
	}

	public Menu allowPlayerInventoryDrag() {
		requireMainThread();
		playerInventoryDragAllowed = true;
		return this;
	}

	public Menu reopenable() {
		requireMainThread();
		reopenable = true;
		return this;
	}

	public boolean open() {
		requireMainThread();
		if (state != State.NEW) return isOpen();
		if (!available()) return false;
		state = State.OPENING;
		try {
			InventoryView view = player.openInventory(inventory);
			if (state != State.OPENING || view == null || view.getTopInventory().getHolder(false) != this || !viewing()) return false;
			if (!available()) {
				shutdown();
				return false;
			}
			state = State.OPEN;
			return true;
		} finally {
			if (state == State.OPENING) state = State.NEW;
		}
	}

	boolean canOpen(Player viewer) {
		return state == State.OPENING && viewer == player && available();
	}

	private boolean available() {
		return owner.isEnabled() && HLib.getInstance().isEnabled() && player.isOnline();
	}

	private boolean viewing() {
		return player.getOpenInventory().getTopInventory().getHolder(false) == this;
	}

	public boolean isOpen() {
		requireMainThread();
		return state == State.OPEN && available() && viewing();
	}

	public void close() {
		requireMainThread();
		if (viewing()) player.closeInventory();
	}

	public static void closeAll(Plugin owner) {
		requireMainThread();
		Objects.requireNonNull(owner, "owner");
		Bukkit.getOnlinePlayers().forEach(player -> {
			if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu && menu.owner == owner) player.closeInventory();
		});
	}

	void click(Player viewer, int slot, ClickType type, int hotbarButton) {
		if (viewer != player || pending || !buttonsEnabled || slot < 0 || slot >= buttons.length || !isOpen()) return;
		Button button = buttonAt(slot);
		if (button == null || !button.clicks().contains(type)) return;
		pending = true;
		long generation = clickGeneration;
		Scheduler.Bukkit.doSync(() -> {
			if (generation != clickGeneration) return;
			pending = false;
			if (isOpen() && buttonAt(slot) == button) button.action().accept(new Click(this, slot, type, hotbarButton));
		});
	}

	void closed(InventoryCloseEvent.Reason reason) {
		if (state != State.OPEN && state != State.OPENING) return;
		clickGeneration++;
		pending = false;
		Consumer<InventoryCloseEvent.Reason> action = closeAction;
		if (reopenable && reason != InventoryCloseEvent.Reason.DISCONNECT) {
			state = State.NEW;
		} else {
			state = State.CLOSED;
			Arrays.fill(buttons, null);
			background = null;
			closeAction = null;
		}
		if (action != null && owner.isEnabled() && HLib.getInstance().isEnabled()) action.accept(reason);
	}

	void shutdown() {
		reopenable = false;
		closeAction = null;
		close();
		closed(InventoryCloseEvent.Reason.PLUGIN);
	}

	public record Click(Menu menu, int slot, ClickType type, int hotbarButton) {
		public Player player() {
			return menu.getPlayer();
		}
	}

	private record Button(Set<ClickType> clicks, Consumer<Click> action) {}

	private enum State {
		NEW, OPENING, OPEN, CLOSED
	}
}