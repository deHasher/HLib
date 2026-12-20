package net.dehasher.hlib;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemBuilderTest {
	private static ItemStack stack(Material type, int amount, int maximum) {
		ItemStack item = mock(ItemStack.class);
		AtomicInteger count = new AtomicInteger(amount);
		when(item.getType()).thenReturn(type);
		when(item.getAmount()).thenAnswer(_ -> count.get());
		when(item.getMaxStackSize()).thenReturn(maximum);
		when(item.isEmpty()).thenAnswer(_ -> count.get() == 0);
		when(item.isSimilar(any(ItemStack.class))).thenAnswer(call -> call.getArgument(0, ItemStack.class).getType() == type);
		when(item.clone()).thenAnswer(_ -> stack(type, count.get(), maximum));
		doAnswer(call -> {
			count.set(call.getArgument(0));
			return null;
		}).when(item).setAmount(anyInt());
		return item;
	}

	@Test
	void sourceTemplateItsCopyAndBuiltStacksAreIndependent() {
		ItemStack source = stack(mock(Material.class), 3, 64);
		ItemBuilder original = ItemBuilder.create(source);
		source.setAmount(42);
		ItemBuilder copy = ItemBuilder.create(original).setAmount(8);
		ItemStack built = original.build();
		assertEquals(3, built.getAmount());
		built.setAmount(5);
		assertEquals(3, original.build().getAmount());
		original.setAmount(12);
		assertEquals(8, copy.build().getAmount());
		assertEquals(42, source.getAmount());
		assertThrows(IllegalArgumentException.class, () -> original.setAmount(0));
	}

	@ParameterizedTest
	@CsvSource({"16, 64", "64, 16"})
	void topsUpSimilarStacksBeforeFillingEmptySlotsAndCommitsOnlyOnce(int itemLimit, int inventoryLimit) {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
			Material type = mock(Material.class);
			Material other = mock(Material.class);
			ItemBuilder reward = ItemBuilder.create(stack(type, 1, itemLimit)).setAmount(27);
			Player player = mock(Player.class);
			PlayerInventory inventory = mock(PlayerInventory.class);
			ItemStack[] before = {null, stack(type, 13, itemLimit), stack(other, 4, itemLimit), stack(type, 0, itemLimit), stack(type, 12, itemLimit), null};
			when(player.getInventory()).thenReturn(inventory);
			when(inventory.getStorageContents()).thenReturn(before);
			when(inventory.getMaxStackSize()).thenReturn(inventoryLimit);

			assertTrue(reward.canGive(player));
			verify(inventory, never()).setStorageContents(any());
			assertTrue(reward.give(player));
			ArgumentCaptor<ItemStack[]> written = ArgumentCaptor.forClass(ItemStack[].class);
			verify(inventory).setStorageContents(written.capture());
			ItemStack[] after = written.getValue();
			assertEquals(6, after.length);
			assertEquals(16, after[0].getAmount());
			assertEquals(16, after[1].getAmount());
			assertSame(other, after[2].getType());
			assertEquals(4, after[2].getAmount());
			assertEquals(4, after[3].getAmount());
			assertEquals(16, after[4].getAmount());
			assertNull(after[5]);
			assertNull(before[0]);
			assertEquals(13, before[1].getAmount());
			assertEquals(0, before[3].getAmount());
			assertEquals(12, before[4].getAmount());
		}
	}

	@Test
	void rechecksCapacityAfterPreviewAndLeavesNoPartialRewardWhenOneItemDoesNotFit() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
			Material type = mock(Material.class);
			ItemBuilder reward = ItemBuilder.create(stack(type, 17, 16));
			Player player = mock(Player.class);
			PlayerInventory inventory = mock(PlayerInventory.class);
			ItemStack[] storage = {stack(type, 15, 16), null};
			when(player.getInventory()).thenReturn(inventory);
			when(inventory.getStorageContents()).thenReturn(storage);
			when(inventory.getMaxStackSize()).thenReturn(64);

			assertTrue(reward.canGive(player));
			storage[1] = stack(type, 1, 16);
			assertFalse(reward.give(player));
			assertFalse(reward.canGive(player));
			verify(inventory, never()).setStorageContents(any());
			assertEquals(15, storage[0].getAmount());
			assertEquals(1, storage[1].getAmount());
		}
	}

	@Test
	void rejectsOffThreadDeliveryBeforeAccessingTheInventory() {
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::isPrimaryThread).thenReturn(false);
			Player player = mock(Player.class);
			ItemBuilder reward = ItemBuilder.create(stack(mock(Material.class), 1, 16));
			assertThrows(IllegalStateException.class, () -> reward.canGive(player));
			assertThrows(IllegalStateException.class, () -> reward.give(player));
			verifyNoInteractions(player);
		}
	}

	@Test
	@SuppressWarnings("HttpUrlsUsage")
	void normalizesRawAndEncodedHeadTexturesToTheSameHash() {
		assertEquals("", ItemBuilder.normalizeHeadTexture(null));
		assertEquals("", ItemBuilder.normalizeHeadTexture(""));
		assertEquals("b", ItemBuilder.normalizeHeadTexture("B"));
		assertEquals("a90f", ItemBuilder.normalizeHeadTexture("A90F"));
		assertEquals("a90f", ItemBuilder.normalizeHeadTexture(texture("http://textures.minecraft.net/texture/A90F")));
		assertEquals("a90f", ItemBuilder.normalizeHeadTexture(texture("https://TEXTURES.MINECRAFT.NET/texture/a90f")));
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"ftp://textures.minecraft.net/texture/abc",
		"https://textures.minecraft.net.example.org/texture/abc",
		"https://user@textures.minecraft.net/texture/abc",
		"https://textures.minecraft.net:443/texture/abc",
		"https://textures.minecraft.net/texture/abc?query",
		"https://textures.minecraft.net/texture/abc#fragment",
		"https://textures.minecraft.net/skin/abc",
		"https://textures.minecraft.net/texture/",
		"https://textures.minecraft.net/texture/abcG"
	})
	void rejectsInvalidSkinUrls(String url) {
		assertThrows(IllegalArgumentException.class, () -> ItemBuilder.normalizeHeadTexture(texture(url)));
	}

	private static String texture(String url) {
		String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}";
		return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
	}
}