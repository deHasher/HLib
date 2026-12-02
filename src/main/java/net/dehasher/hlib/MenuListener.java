package net.dehasher.hlib;

import net.dehasher.hlib.platform.bukkit.HLib;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;

public final class MenuListener implements Listener {
	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onInventoryOpenEvent(InventoryOpenEvent e) {
		if (e.getInventory().getHolder(false) instanceof Menu menu && (!(e.getPlayer() instanceof Player player) || !menu.canOpen(player))) e.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.HIGHEST)
	public void onInventoryClickEvent(InventoryClickEvent e) {
		click(e, EventPriority.HIGHEST);
	}

	@EventHandler(priority = EventPriority.HIGHEST)
	public void onInventoryDragEvent(InventoryDragEvent e) {
		drag(e, EventPriority.HIGHEST);
	}

	private static void click(InventoryClickEvent e, EventPriority priority) {
		boolean creative = e instanceof InventoryCreativeEvent;
		InventoryView view = creative ? e.getWhoClicked().getOpenInventory() : e.getView();
		if (!(view.getTopInventory().getHolder(false) instanceof Menu menu) || menu.getClickPriority() != priority) return;
		if (e.isCancelled() && !menu.isCancelledClicksAccepted()) return;
		e.setCancelled(true);
		if (!creative && e.getWhoClicked() instanceof Player player) menu.click(player, e.getRawSlot(), e.getClick(), e.getHotbarButton());
	}

	private static void drag(InventoryDragEvent e, EventPriority priority) {
		if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu menu) || menu.getClickPriority() != priority) return;
		if (!menu.isPlayerInventoryDragAllowed() || e.getRawSlots().stream().anyMatch(slot -> slot < menu.getInventory().getSize())) e.setCancelled(true);
	}

	public static final class Early implements Listener {
		@EventHandler(priority = EventPriority.LOWEST)
		public void onInventoryClickEvent(InventoryClickEvent e) {
			click(e, EventPriority.LOWEST);
		}

		@EventHandler(priority = EventPriority.LOWEST)
		public void onInventoryDragEvent(InventoryDragEvent e) {
			drag(e, EventPriority.LOWEST);
		}
	}

	public static final class Normal implements Listener {
		@EventHandler(priority = EventPriority.NORMAL)
		public void onInventoryClickEvent(InventoryClickEvent e) {
			click(e, EventPriority.NORMAL);
		}

		@EventHandler(priority = EventPriority.NORMAL)
		public void onInventoryDragEvent(InventoryDragEvent e) {
			drag(e, EventPriority.NORMAL);
		}
	}

	@EventHandler
	public void onInventoryCloseEvent(InventoryCloseEvent e) {
		if (e.getInventory().getHolder(false) instanceof Menu menu && e.getPlayer() == menu.getPlayer()) menu.closed(e.getReason());
	}

	@EventHandler
	public void onPlayerQuitEvent(PlayerQuitEvent e) {
		Player player = e.getPlayer();
		if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu && menu.getPlayer() == player) menu.closed(InventoryCloseEvent.Reason.DISCONNECT);
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onPluginDisableEvent(PluginDisableEvent e) {
		Plugin plugin = e.getPlugin();
		Bukkit.getOnlinePlayers().forEach(player -> {
			if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu && (menu.getOwner() == plugin || plugin == HLib.getInstance())) menu.shutdown();
		});
	}
}