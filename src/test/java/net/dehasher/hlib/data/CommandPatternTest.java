package net.dehasher.hlib.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.stream.IntStream;
import static net.dehasher.hlib.data.CompiledPattern.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandPatternTest {
	@Test
	void capturesColumnAndIndexTogetherWithoutLosingRepeatedOrAdjacentTags() {
		String template = "give <player> <item_id2:0><item_id2:1> <amount:99999999999999999999> <player>";

		assertEquals(List.of("player", "item_id2:0", "item_id2:1", "amount:99999999999999999999", "player"),
				CART_PLACEHOLDER.matcher(template).results().map(match -> match.group(1)).toList());
	}

	@ParameterizedTest
	@ValueSource(strings = {"<>", "<Player>", "<игрок>", "<a-b>", "<:1>", "<name:>", "<name:-1>", "<name:1:0>", "<name: 2>", "<name:２>", "<papi:player_name>"})
	void malformedOrUnrelatedTagsDoNotMatchInsideCommands(String tag) {
		assertFalse(CART_PLACEHOLDER.find("give " + tag + " 1"));
	}

	@Test
	void commandArgumentsAllowExactlyTheDocumentedAsciiCharacters() {
		String allowed = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ_:.+/@%&=,-";

		assertFalse(COMMAND_ARGUMENT.matches(""));
		IntStream.range(0, 128).forEach(code -> assertEquals(allowed.indexOf(code) >= 0,
				COMMAND_ARGUMENT.matches("a" + (char) code + "b"), () -> "ASCII " + code));
	}

	@Test
	void unicodeLettersAndNumbersAreValidButWhitespaceAndControlsAreNot() {
		assertTrue(COMMAND_ARGUMENT.matches("ключ:一.５_Ⅵ+٢"));
		assertFalse(COMMAND_ARGUMENT.matches("key\u00A05"));
		assertFalse(COMMAND_ARGUMENT.matches("key\u200B5"));
		assertFalse(COMMAND_ARGUMENT.matches("key\u20285"));
		assertFalse(COMMAND_ARGUMENT.matches("<name:1>"));
		assertFalse(COMMAND_ARGUMENT.matches("Alex\n"));
	}

	@Test
	void singleArgumentAndWorldEditCommandHaveDistinctRules() {
		assertTrue(FAWE_COMMAND_CHARACTERS.matches("//set minecraft:stone,5%air"));
		assertFalse(COMMAND_ARGUMENT.matches("//set minecraft:stone,5%air"));
		assertTrue(COMMAND_ARGUMENT.matches("reward+1.25"));
		assertFalse(FAWE_COMMAND_CHARACTERS.matches("reward+1.25"));
	}
}