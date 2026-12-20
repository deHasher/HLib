package net.dehasher.hlib;

import net.dehasher.hlib.config.Info;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import static org.junit.jupiter.api.Assertions.*;

class ColorTest {
	@Test
	void playerFormattingCannotCreateActionsOrResolveServerTags() {
		String actions = "<click:run_command:'/help'><hover:show_text:'hint'><insert:'text'><glyph:star></insert></hover></click>";
		Component playerText = Color.playerComponent("<green>Привет</green> " + actions + "<PAPI:player_name>");
		Component rendered = Color.component("<message>", Placeholder.component("message", playerText));

		assertEquals("Привет " + actions, Color.plain(rendered));
		assertTrue(Color.Legacy.serialize(rendered).startsWith("§aПривет"));
		rendered.iterable(ComponentIteratorType.DEPTH_FIRST).forEach(part -> {
			assertNull(part.clickEvent());
			assertNull(part.hoverEvent());
			assertNull(part.insertion());
		});
	}

	@ParameterizedTest
	@ValueSource(strings = {"<PAPI:player_name>", "<placeholderapi:'a>b':<nested>>", "<pa&api:player_name>", "<pa<red>pi:player_name>"})
	void stripsPlaceholdersEvenWhenTheNameAppearsOnlyAfterColorParsing(String placeholder) {
		String input = "&bДо" + placeholder + "после";

		assertEquals("&bДопосле", Color.stripPlayerPlaceholders(input));
		assertEquals("Допосле", Color.plain(Color.playerComponent(input)));
	}

	@Test
	void legacyOutputPreservesTrailingStyleAndLiteralGlyphs() {
		assertEquals("§f<glyph:icon> §x§a§1§e§1§e§6", Color.playerLegacy("&f<glyph:icon> {#a1e1e6}<papi:player_name>"));
		assertEquals("§aText§6§l", Color.playerLegacy("<green>Text<gold><bold>"));
	}

	@Test
	void gradientsInterpolateByUnicodeCodePoint() {
		String gradient = "{#000000>}A🗝Б{#ffffff<}";

		assertEquals("A🗝Б", Color.plain(Color.playerComponent(gradient)));
		assertEquals(Color.Legacy.set("&#000000A&#7f7f7f🗝&#ffffffБ"), Color.Legacy.set(gradient));
	}

	@Test
	void interactionValuePreservesTheEntireArgumentAcrossClickHoverInsertAndText() {
		String command = "/reply Alex 'yes' \"no\" \\ <gold> §a  ";
		Component message = Color.component("<click:suggest_command:'<command>'><hover:show_text:'<command>'><insert:'<command>'><command></insert></hover></click>",
				Color.interactionValue("command", command), Placeholder.unparsed("command", command)).compact();

		assertEquals(command, Color.plain(message));
		assertEquals(ClickEvent.suggestCommand(command), message.clickEvent());
		assertEquals(command, message.insertion());
		HoverEvent<?> hover = message.hoverEvent();
		assertNotNull(hover);
		assertEquals(command, Color.plain(assertInstanceOf(Component.class, hover.value())));
	}

	@Test
	void transportCapturesGlobalsInTrustedFragmentsAndKeepsPlayerComponentsLiteral() {
		Map<String, Component> bindings = new ConcurrentHashMap<>();
		bindings.put("player", Component.text("Игрок <prefix>", NamedTextColor.AQUA));
		Color.Template template = new Color.Template("<badge> <player>", bindings, Map.of("badge", "<gold><site_url></gold>"));
		bindings.clear();

		Color.Template sent = template.forTransport();
		Color.Template received = Color.Template.decode(sent.text(), sent.encodeBindings());
		assertEquals(Map.of("prefix", Info.Placeholders.prefix, "site_url", Info.Placeholders.site_url), sent.globals());
		assertEquals(sent, received);
		assertEquals(Info.Placeholders.site_url + " Игрок <prefix>", Color.plain(received.componentFor(null)));
	}

	@Test
	void receiverRendersWithRemoteGlobalsFromTheWire() {
		String payload = "{\"components\":{\"name\":\"Alex\"},\"parsed\":{},\"globals\":{\"prefix\":\"<green>[Proxy] \",\"site_url\":\"proxy.example\"}}";
		Color.Template template = Color.Template.decode("<prefix><name> <site_url>", payload);

		assertEquals("[Proxy] Alex proxy.example", Color.plain(template.componentFor(null)));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"components\":{},\"parsed\":{},\"extra\":{}}",
			"{\"components\":{\"name\":\"Alex\"},\"parsed\":{\"name\":\"Sam\"}}",
			"{\"components\":{},\"parsed\":{\"name\":123}}",
			"{\"components\":{},\"parsed\":{},\"globals\":{\"prefix\":\"[Proxy]\"}}"
	})
	void invalidOrAmbiguousBindingsAreRejectedBeforeRendering(String payload) {
		assertThrows(IllegalArgumentException.class, () -> Color.Template.decode("<name>", payload));
	}
}