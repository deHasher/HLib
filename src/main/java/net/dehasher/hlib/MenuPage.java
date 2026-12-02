package net.dehasher.hlib;

import lombok.Getter;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;

public final class MenuPage<T> {
	private final Menu menu;
	private List<T> entries;
	private final List<Integer> slots;
	private final BiConsumer<Integer, T> draw;
	private final Map<Integer, Navigation> navigation = new LinkedHashMap<>();
	private Consumer<MenuPage<T>> onPage;
	@Getter
	private int index;

	MenuPage(Menu menu, List<T> entries, List<Integer> slots, BiConsumer<Integer, T> draw) {
		this.menu = Objects.requireNonNull(menu, "menu");
		this.entries = List.copyOf(entries);
		this.slots = List.copyOf(slots);
		this.draw = Objects.requireNonNull(draw, "draw");
		int size = menu.getInventory().getSize();
		if (this.slots.isEmpty() || this.slots.stream().anyMatch(slot -> slot < 0 || slot >= size)) {
			throw new IllegalArgumentException("Content slots must be nonempty and inside the menu");
		}
		if (this.slots.stream().distinct().count() != this.slots.size()) throw new IllegalArgumentException("Content slots must be unique");
	}

	public MenuPage<T> previous(int slot, ItemBuilder item, ClickType... types) {
		Menu.requireMainThread();
		return previous(slot, item.build(menu.getPlayer()), types);
	}

	public MenuPage<T> previous(int slot, ItemStack item, ClickType... types) {
		return navigation(slot, -1, item, types);
	}

	public MenuPage<T> next(int slot, ItemBuilder item, ClickType... types) {
		Menu.requireMainThread();
		return next(slot, item.build(menu.getPlayer()), types);
	}

	public MenuPage<T> next(int slot, ItemStack item, ClickType... types) {
		return navigation(slot, 1, item, types);
	}

	private MenuPage<T> navigation(int slot, int step, ItemStack item, ClickType[] types) {
		Menu.requireMainThread();
		if (slot < 0 || slot >= menu.getInventory().getSize() || slots.contains(slot)) throw new IllegalArgumentException("Invalid navigation slot: " + slot);
		if (item.isEmpty()) throw new IllegalArgumentException("Navigation needs a visible item");
		Navigation existing = navigation.get(slot);
		if (existing != null && existing.step() != step) throw new IllegalArgumentException("Navigation directions share slot " + slot);
		navigation.put(slot, new Navigation(step, item.clone(), types.clone()));
		return this;
	}

	public MenuPage<T> onPage(Consumer<MenuPage<T>> action) {
		Menu.requireMainThread();
		onPage = Objects.requireNonNull(action, "action");
		return this;
	}

	public int getPageCount() {
		return Math.max(1, Math.ceilDiv(entries.size(), slots.size()));
	}

	public boolean hasPrevious() {
		return index > 0;
	}

	public boolean hasNext() {
		return index < getPageCount() - 1;
	}

	public MenuPage<T> refresh(List<T> entries) {
		Menu.requireMainThread();
		this.entries = List.copyOf(entries);
		return show(index);
	}

	public MenuPage<T> show(int requestedPage) {
		Menu.requireMainThread();
		index = Math.clamp(requestedPage, 0, getPageCount() - 1);
		int start = index * slots.size();
		int length = Math.min(slots.size(), entries.size() - start);
		slots.forEach(menu::clear);
		IntStream.range(0, length).forEach(i -> draw.accept(slots.get(i), entries.get(start + i)));
		navigation.forEach((slot, control) -> {
			boolean active = control.step() < 0 ? hasPrevious() : hasNext();
			if (active) menu.button(slot, control.item(), click -> show(index + control.step()), control.types());
			else menu.item(slot, control.item());
		});
		if (onPage != null) onPage.accept(this);
		return this;
	}

	private record Navigation(int step, ItemStack item, ClickType[] types) {}
}