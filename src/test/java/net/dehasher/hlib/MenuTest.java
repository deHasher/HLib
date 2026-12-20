package net.dehasher.hlib;

import com.google.common.collect.Lists;
import net.dehasher.hlib.platform.bukkit.HLib;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import static net.dehasher.hlib.OfflineTest.whenStatic;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuTest {
	@AutoClose
	private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
	@AutoClose
	private final MockedStatic<HLib> library = mockStatic(HLib.class);
	private final Plugin owner = mock(Plugin.class);
	private final Player player = mock(Player.class);
	private final InventoryView view = mock(InventoryView.class);
	private final MenuListener listener = new MenuListener();
	private final Queue<Runnable> nextTick = new ArrayDeque<>();
	private final List<Menu.Click> handled = Lists.newArrayList();
	private Menu menu;

	@BeforeEach
	void setUp() {
		HLib plugin = mock(HLib.class);
		whenStatic(library, HLib::getInstance).thenReturn(plugin);
		when(plugin.isEnabled()).thenReturn(true);
		when(owner.isEnabled()).thenReturn(true);
		when(player.isOnline()).thenReturn(true);
		BukkitScheduler scheduler = mock(BukkitScheduler.class);
		when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> {
			nextTick.add(call.getArgument(1));
			return null;
		});
		bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
		bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
		bukkit.when(() -> Bukkit.createInventory(any(Menu.class), anyInt(), any(Component.class)))
				.thenAnswer(call -> inventory(call.getArgument(0), call.getArgument(1)));
		menu = Menu.create(owner, player, 1, Component.empty());
		when(view.getTopInventory()).thenReturn(menu.getInventory());
		when(view.getPlayer()).thenReturn(player);
		when(player.openInventory(menu.getInventory())).thenReturn(view);
		when(player.getOpenInventory()).thenReturn(view);
	}

	private static Inventory inventory(Menu holder, int size) {
		Inventory inventory = mock(Inventory.class);
		ItemStack[] slots = new ItemStack[size];
		when(inventory.getSize()).thenReturn(size);
		when(inventory.getHolder(false)).thenReturn(holder);
		when(inventory.getItem(anyInt())).thenAnswer(call -> slots[call.getArgument(0, Integer.class)]);
		doAnswer(call -> {
			slots[call.getArgument(0, Integer.class)] = call.getArgument(1);
			return null;
		}).when(inventory).setItem(anyInt(), nullable(ItemStack.class));
		return inventory;
	}

	private static ItemStack icon() {
		ItemStack item = mock(ItemStack.class);
		when(item.clone()).thenAnswer(_ -> icon());
		return item;
	}

	@SuppressWarnings("UnstableApiUsage")
	private void click(int slot, ClickType type) {
		InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.NOTHING);
		listener.onInventoryClickEvent(event);
		assertTrue(event.isCancelled());
	}

	@Test
	void validatesAllPositionsBeforeChangingIconsOrBindings() {
		assertThrows(IllegalArgumentException.class, () -> Menu.create(owner, player, 0, Component.empty()));
		assertThrows(IllegalArgumentException.class, () -> Menu.create(owner, player, 7, Component.empty()));
		assertEquals(54, Menu.create(owner, player, 6, Component.empty()).getInventory().getSize());
		ItemStack template = icon();
		menu.button(List.of(0, 8), template, handled::add);
		ItemStack first = menu.getInventory().getItem(0);
		assertNotNull(first);
		assertNotSame(template, first);
		assertNotNull(menu.getInventory().getItem(8));
		assertNotSame(first, menu.getInventory().getItem(8));
		assertThrows(IndexOutOfBoundsException.class, () -> menu.item(List.of(0, 9), template));
		assertSame(first, menu.getInventory().getItem(0));
		assertTrue(menu.open());
		click(0, ClickType.LEFT);
		nextTick.remove().run();
		assertEquals(List.of(new Menu.Click(menu, 0, ClickType.LEFT, -1)), handled);
	}

	@Test
	@SuppressWarnings("UnstableApiUsage")
	void ignoresForeignOutsideAndBottomClicksAndReservesOnlyOneActionPerTick() {
		menu.onClick(2, handled::add, ClickType.NUMBER_KEY);
		menu.onBackgroundClick(handled::add, ClickType.RIGHT);
		assertTrue(menu.open());
		menu.click(mock(Player.class), 2, ClickType.NUMBER_KEY, 0);
		click(-999, ClickType.RIGHT);
		click(9, ClickType.RIGHT);
		click(2, ClickType.RIGHT);
		assertTrue(nextTick.isEmpty());
		InventoryClickEvent number = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 2, ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP, 6);
		listener.onInventoryClickEvent(number);
		assertTrue(number.isCancelled());
		click(3, ClickType.RIGHT);
		assertTrue(handled.isEmpty());
		assertEquals(1, nextTick.size());
		nextTick.remove().run();
		assertEquals(List.of(new Menu.Click(menu, 2, ClickType.NUMBER_KEY, 6)), handled);
		assertSame(player, handled.getFirst().player());
		menu.clear(2);
		click(2, ClickType.RIGHT);
		nextTick.remove().run();
		assertEquals(new Menu.Click(menu, 2, ClickType.RIGHT, -1), handled.get(1));
	}

	@Test
	void discardsQueuedActionIfSlotIsReboundOrViewIsReplaced() {
		assertTrue(menu.onClick(1, handled::add).open());
		click(1, ClickType.LEFT);
		menu.onClick(1, handled::add);
		nextTick.remove().run();
		assertTrue(handled.isEmpty());
		click(1, ClickType.LEFT);
		Inventory different = mock(Inventory.class);
		when(view.getTopInventory()).thenReturn(different);
		nextTick.remove().run();
		assertTrue(handled.isEmpty());
	}

	@Test
	void disabledButtonsCancelPendingClickWithoutUnlockingItsReplacement() {
		assertTrue(menu.onClick(List.of(1, 2), handled::add).open());
		click(1, ClickType.LEFT);
		menu.setButtonsEnabled(false);
		click(2, ClickType.LEFT);
		menu.setButtonsEnabled(true);
		click(2, ClickType.LEFT);
		assertEquals(2, nextTick.size());
		nextTick.remove().run();
		click(1, ClickType.LEFT);
		assertEquals(1, nextTick.size());
		nextTick.remove().run();
		assertEquals(List.of(new Menu.Click(menu, 2, ClickType.LEFT, -1)), handled);
	}

	@Test
	@SuppressWarnings("UnstableApiUsage")
	void cancelledOpenCanBeRetriedAndReopeningInvalidatesOldActions() {
		List<InventoryCloseEvent.Reason> reasons = Lists.newArrayList();
		menu.reopenable().onClose(reasons::add).onClick(List.of(0, 8), handled::add);
		when(player.openInventory(menu.getInventory())).thenReturn(null, view);
		assertFalse(menu.open());
		assertTrue(menu.open());
		click(0, ClickType.LEFT);
		InventoryCloseEvent close = new InventoryCloseEvent(view, InventoryCloseEvent.Reason.PLAYER);
		listener.onInventoryCloseEvent(close);
		listener.onInventoryCloseEvent(close);
		assertFalse(menu.isOpen());
		assertTrue(menu.open());
		click(8, ClickType.LEFT);
		nextTick.remove().run();
		nextTick.remove().run();
		assertEquals(List.of(new Menu.Click(menu, 8, ClickType.LEFT, -1)), handled);
		listener.onInventoryCloseEvent(new InventoryCloseEvent(view, InventoryCloseEvent.Reason.DISCONNECT));
		assertFalse(menu.open());
		assertEquals(List.of(InventoryCloseEvent.Reason.PLAYER, InventoryCloseEvent.Reason.DISCONNECT), reasons);
	}

	@Test
	@SuppressWarnings("UnstableApiUsage")
	void disablingTheOwnerClosesTheWindowAndDropsCallbacksEvenForReopenableMenus() {
		assertTrue(menu.reopenable().onClose(reason -> fail()).onClick(1, handled::add).open());
		click(1, ClickType.LEFT);
		bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player));
		listener.onPluginDisableEvent(new PluginDisableEvent(mock(Plugin.class)));
		verify(player, never()).closeInventory();
		listener.onPluginDisableEvent(new PluginDisableEvent(owner));
		verify(player).closeInventory();
		nextTick.remove().run();
		assertTrue(handled.isEmpty());
		assertFalse(menu.open());
	}

	@Test
	@SuppressWarnings("UnstableApiUsage")
	void respectsCancellationAndConfiguredPriority() {
		assertTrue(menu.onClick(1, handled::add).open());
		InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 1, ClickType.LEFT, InventoryAction.PICKUP_ALL);
		event.setCancelled(true);
		listener.onInventoryClickEvent(event);
		menu.acceptCancelledClicks().earlyClicks();
		listener.onInventoryClickEvent(event);
		new MenuListener.Normal().onInventoryClickEvent(event);
		assertTrue(nextTick.isEmpty());
		new MenuListener.Early().onInventoryClickEvent(event);
		assertTrue(event.isCancelled());
		nextTick.remove().run();
		assertEquals(List.of(new Menu.Click(menu, 1, ClickType.LEFT, -1)), handled);
	}

	@Test
	@SuppressWarnings("UnstableApiUsage")
	void permitsOptedInDragOnlyWhenEveryRawSlotIsBelowMenu() {
		assertTrue(menu.open());
		ItemStack item = icon();
		InventoryDragEvent blocked = new InventoryDragEvent(view, null, item, false, Map.of(9, item));
		listener.onInventoryDragEvent(blocked);
		assertTrue(blocked.isCancelled());
		menu.allowPlayerInventoryDrag();
		InventoryDragEvent allowed = new InventoryDragEvent(view, null, item, false, Map.of(9, item, 10, item));
		listener.onInventoryDragEvent(allowed);
		assertFalse(allowed.isCancelled());
		InventoryDragEvent mixed = new InventoryDragEvent(view, null, item, false, Map.of(8, item, 9, item));
		listener.onInventoryDragEvent(mixed);
		assertTrue(mixed.isCancelled());
	}

	@Test
	void rejectsDuplicateOutOfRangeAndOverlappingPaginationSlots() {
		List<String> entries = List.of("A");
		List.of(List.<Integer>of(), List.of(1, 1), List.of(-1), List.of(9)).forEach(slots ->
				assertThrows(IllegalArgumentException.class, () -> menu.pagination(entries, slots, (slot, entry) -> fail())));
		MenuPage<String> page = menu.pagination(entries, List.of(2), (slot, entry) -> fail()).previous(0, icon());
		assertThrows(IllegalArgumentException.class, () -> page.next(2, icon()));
		assertThrows(IllegalArgumentException.class, () -> page.next(0, icon()));
		assertThrows(IllegalArgumentException.class, () -> page.next(9, icon()));
	}

	@Test
	void paginatesSnapshotsInLayoutOrderAndRemovesStaleIconsAndActionsOnRefresh() {
		List<String> entries = Lists.newArrayList("A", "B", "C");
		List<Integer> slots = Lists.newArrayList(6, 3);
		List<String> selected = Lists.newArrayList();
		List<Integer> pages = Lists.newArrayList();
		MenuPage<String> page = menu.pagination(entries, slots, (slot, entry) -> menu.button(slot, icon(), click -> selected.add(entry)))
				.previous(0, icon()).next(8, icon(), ClickType.RIGHT)
				.onPage(current -> pages.add(current.getIndex()));
		entries.clear();
		slots.clear();
		page.show(Integer.MIN_VALUE);
		assertTrue(menu.open());
		assertEquals(2, page.getPageCount());
		assertFalse(page.hasPrevious());
		assertTrue(page.hasNext());
		click(0, ClickType.LEFT);
		click(8, ClickType.LEFT);
		assertTrue(nextTick.isEmpty());
		click(3, ClickType.LEFT);
		nextTick.remove().run();
		click(8, ClickType.RIGHT);
		nextTick.remove().run();
		assertTrue(page.hasPrevious());
		assertFalse(page.hasNext());
		assertNotNull(menu.getInventory().getItem(8));
		assertNull(menu.getInventory().getItem(3));
		click(3, ClickType.LEFT);
		click(8, ClickType.RIGHT);
		assertTrue(nextTick.isEmpty());
		click(6, ClickType.LEFT);
		nextTick.remove().run();
		assertEquals(List.of("B", "C"), selected);
		page.refresh(List.of("D", "E"));
		assertEquals(1, page.getPageCount());
		assertEquals(0, page.getIndex());
		click(6, ClickType.LEFT);
		page.refresh(List.of());
		nextTick.remove().run();
		assertEquals(List.of("B", "C"), selected);
		assertEquals(1, page.getPageCount());
		assertNull(menu.getInventory().getItem(6));
		assertNull(menu.getInventory().getItem(3));
		assertEquals(List.of(0, 1, 0, 0), pages);
	}
}