# Основной API

Эта страница описывает классы, с которых стоит начинать. Полный перечень публичных классов находится в [каталоге API](API-Reference).

## Цвета и компоненты

Шаблоны сообщений, заголовков, названий и описаний предметов используют MiniMessage. Пишите именованные цвета `<green>`, RGB `<#55ff55>`, градиенты `<gradient:#55ff55:#00aaff>текст</gradient>`. Подсказка и действие задаются вокруг той части текста, к которой они относятся. [Формат MiniMessage](https://docs.papermc.io/adventure/minimessage/format/)

```java
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

public final class AuthorMessage {
	public static void send(Player viewer, String playerName) {
		Component message = Color.component(
				"<prefix> <hover:show_text:'<gray>Автор сообщения'><aqua><name></aqua></hover>",
				Placeholder.unparsed("name", playerName)
		);
		Informer.send(viewer, message);
	}
}
```

Для буквальных значений, например ников, используйте `Placeholder.unparsed`. Если поле разрешает пользовательские цвета, передайте `Placeholder.component("message", Color.playerComponent(input))`. Заранее построенное сервером оформление передавайте как `Placeholder.component`. Для вычисляемого действия HLib предоставляет `Color.interactionValue("command", command)`. Используйте его при разборе шаблона вида `<click:suggest_command:'<command>'>Ответить</click>` или `<insert:'<command>'>Вставить</insert>`. Имя подстановки занимает весь аргумент значения. HLib экранирует значение как целый строковый аргумент и передаёт его стандартному обработчику MiniMessage. Кавычки, пробелы и угловые скобки сохраняются. Команду формируйте из проверенных параметров. Для отображения той же строки в тексте или подсказке передайте также `Placeholder.unparsed("command", command)`. Внутри `hover:show_text` можно использовать разрешённые шаблоном теги. [Подстановки MiniMessage](https://docs.papermc.io/adventure/minimessage/dynamic-replacements/)

- `Color.component(template, tags...)` и `Color.setComponent(template)` возвращают компонент. Для Bukkit-получателя `Color.componentFor(player, template, tags...)` также разрешает `<papi:player_name>` и оформительские теги Nexo при наличии этих плагинов.
- `Color.serialize(component)` кодирует готовый компонент в строку MiniMessage. `Color.parse(String)` и `Color.set(String)` возвращают строку MiniMessage.
- `Color.plain(Component)` извлекает простой текст, `Color.clear(String)` сначала разбирает шаблон. `Color.cleanEquals*` сравнивает отображаемый текст.
- `Color.playerComponent(String)` читает разрешённое пользовательское оформление, включая ранее сохранённый текст. Доступны цвета и начертания Minecraft (`&a`, `§l`, `&r`), RGB (`&#ff0000`, `{#ff0000}`, `§x§f§f§0§0§0§0`), градиент `{#ffffff>}текст{#ff0000<}` и косметические теги MiniMessage (цвет, начертание, градиент, радуга, сброс). Ввод игрока очищается от `<papi:...>` и `<placeholderapi:...>`, включая теги, которые становятся видны после разбора цветов. `<glyph:...>`, `<click:...>` и `<hover:...>` обрабатываются этим методом как обычный текст. Готовый компонент передавайте получателю или вставляйте в шаблон через `Placeholder.component`.
- `Color.playerLegacy(String)` преобразует смешанное пользовательское оформление в строку с кодами `§`: поддерживает старые цвета и начертания, RGB, градиенты и косметические теги MiniMessage по контракту `Color.playerComponent`. Сохраняет завершающий цвет и стиль, даже если после них пока нет видимого текста. Например, `"&f<glyph:icon> {#a1e1e6}"` превращается в `"§f<glyph:icon> §x§a§1§e§1§e§6"`. Теги глифов остаются буквальным текстом, события click/hover не создаются, обращения `<papi:...>` и `<placeholderapi:...>` удаляются. Метод подходит для строковых API, которым нужны готовые legacy-коды вместе с сохранёнными тегами следующего обработчика.
- Для работы со старым строковым форматом используйте `Color.Legacy.set(text)`. Например, `"&dТекст"` превращается в `"§dТекст"`, а `"&#ff6600"` - в `"§x§f§f§6§6§0§0"`. Завершающий код цвета сохраняется, даже если за ним пока нет текста. `Color.Legacy.clear(text)` удаляет это оформление. `Color.Legacy.setComponent(text)` возвращает компонент из такой строки, `Color.Legacy.serialize(component)` кодирует компонент для строкового API с поддержкой RGB. Эти методы читают угловые скобки в исходной legacy-строке буквально. Для пользовательского текста со смешанным оформлением предназначены `Color.playerComponent(text)` с результатом-компонентом и `Color.playerLegacy(text)` со строковым результатом.
- `Color.stripPlayerPlaceholders(String)` удаляет обращения к PlaceholderAPI перед передачей текста внешнему форматтеру. Если тег становится виден только после разбора цветов, метод находит его в исходной строке и сохраняет запись цветов и текст вокруг. Если безопасно выделить такой фрагмент не удалось, результатом будет пустая строка.
- `Color.stripPlayerPlaceholders(String[])` очищает аргументы команды, включая тег, пересекающий несколько аргументов. Метод сохраняет число аргументов и их границы. Если очистка удалила весь ввод или безопасно выделить тег не удалось, он возвращает `null` для отмены команды.
- `Color.getPlayerColor(String)` принимает один цвет для аргумента команды, включая `a`, `&a`, `red`, `<red>` и RGB. Для неизвестного значения, градиента или начертания метод возвращает `null`.
- `Color.literal(String)` экранирует значение для вставки в текстовый узел. При нескольких подстановках передавайте их одним набором `TagResolver` в `component`.

Adventure-компоненты HLib используют API платформы, отдельная копия Adventure внутри HLib не поставляется. Компилируйте Bukkit-плагин против Adventure целевого сервера: полный `Velocity.jar` в classpath может незаметно заменить эти классы более новой версией и изменить JVM-сигнатуру вызова при неизменном Java-коде. В самой HLib для общего Bukkit/Velocity classpath используется BOM `{{dependency_version_adventure}}` и подготовленный Velocity без встроенного Kyori; это не основание автоматически повышать Adventure у всех потребителей. Правила разделения зависимостей описаны в [руководстве по сборке](Building-and-Troubleshooting#совместимость-adventure).

## Сообщения

`Informer` выбирает реализацию по текущей платформе.

### Paper/Bukkit

```java
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import org.bukkit.entity.Player;

public final class BukkitMessages {
	public static void notifyPlayer(Player player) {
		Informer.send(player, Color.component("<green>Операция завершена"));
		Informer.sendTitle(player, "<gold>Заголовок\n<white>Подзаголовок", 10, 60, 10);
		Informer.sendActionBar(player, "<yellow>Подсказка");
	}
}
```

Чтобы отправить объявление всем игрокам, вызовите `Informer.broadcast("<aqua>Объявление")`.

Пять аргументов `sendTitle` означают `player`, `message`, `fadeIn`, `stay`, `fadeOut`. Время задаётся в тиках. Передача только части времён не поддерживается.

Строковые сообщения, title и action bar используют PlaceholderAPI только при его наличии. Без него текст остаётся без подстановки внешних placeholders. Переданный `Component` не разбирается повторно как MiniMessage; PlaceholderAPI внутри него автоматически не вызывается.

`Informer.send` и `Informer.broadcast` добавляют к видимым HTTP(S)-адресам в чате действие открытия ссылки. Для домена без схемы, например `example.net/help`, используется `https://example.net/help`. Для каждого найденного адреса HLib получает оформление из тега MiniMessage `<click:open_url:…>` и применяет его ко всем участкам текста этой ссылки. Обработка выполняется после подстановок и учитывает соседние текстовые компоненты: `docs.<site_url>` и `<site_url>/help` сохраняют полный адрес. Цвета, начертания, hover и insertion остаются прежними. Уже заданное действие клика, в том числе у родительского компонента, имеет приоритет; содержимое hover не обрабатывается. Консоль, title, action bar, boss bar и сам `Color.component` автоссылок не добавляют.

Для подписи вместо видимого URL задайте действие явно: `<click:open_url:'https://example.net/help'><aqua>Помощь</aqua></click>`. Если шаблон содержит `docs.<site_url>`, настройка `site_url` должна содержать домен без схемы. Распознавание адресов не выполняет сетевых запросов и не проверяет доступность сайта.

### Velocity

```java
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;

public final class VelocityMessages {
	public static void notifySender(CommandSource source) {
		Informer.send(source, Color.component("<green>Операция завершена"));
		if (source instanceof Player player) {
			Informer.sendTitle(player, "<gold>Заголовок\n<white>Подзаголовок", 10, 60, 10);
			Informer.sendActionBar(player, "<yellow>Подсказка");
		}
	}
}
```

На Velocity `Informer.send` и `Informer.broadcast` передают строковый шаблон по `hlib:main` через текущее серверное соединение получателя. Backend читает `message` и шаблон через `readUTF`. Необязательное третье UTF-поле передаёт именованные компоненты, доверенные фрагменты MiniMessage и, при обращении к `<prefix>` или `<site_url>`, настройки отправившего прокси. Для него используйте `Color.Template.decode(text, bindings).componentFor(player)`. Имена ключей в `bindings` и `parsedBindings` передаются без угловых скобок и следуют правилам `@TagPattern` MiniMessage. Если подстановки формируются на прокси, `new Color.Template(text, Map.of("player", Component.text(name)))` сохраняет значение отдельно от разметки до разбора на backend.

Готовый `Component` отправляется напрямую. До подключения к серверу, при отказе транспорта или при размере пакета больше 32 766 байт HLib разбирает шаблон на прокси. Серверные теги PlaceholderAPI и Nexo доступны при разборе на Bukkit. Для доставки через канал необходим принимающий обработчик на каждом целевом сервере. Velocity регистрирует существующий канал `hlib:main`, чтобы получать события входящих пакетов. Первое UTF-поле задаёт тип пакета. Для типа `message` прокси блокирует пересылку от игрока на backend. Сам прокси отправляет сообщения через текущее серверное соединение игрока. Доступ к backend должен проходить через доверенный прокси.

### Boss bar

```java
import net.dehasher.hlib.Informer;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

public final class LoadingBar {
	public static BossBar show(Player player, double progress) {
		BossBar bar = Informer.BossBar.createBukkit(
				"<green>Загрузка", Informer.BossBar.Color.GREEN, Informer.BossBar.Style.SOLID, progress
		);
		bar.addPlayer(player);
		return bar;
	}
}
```

Передайте долю выполнения от `0.0` до `1.0`. Вызов `LoadingBar.show(player, 0.5D)` покажет наполовину заполненную полосу. Когда загрузка закончится, вызовите `bar.removePlayer(player)`.

### HTTP helper

`Informer.url(...)` и `Informer.head(...)` выполняют синхронный сетевой запрос. Не вызывайте их в main thread сервера. При ошибке методы возвращают пустую строку или `null` и печатают stack trace; статус ответа отдельным объектом не предоставляется.

Поддерживаются GET, POST, JSON POST и HEAD; timeout указывается в секундах, по умолчанию - `3`. `url` возвращает тело ответа, в том числе тело HTTP-ошибки; `head` при статусе от `400` возвращает `null`.

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Scheduler;
import net.kyori.adventure.text.Component;
import java.util.Map;

public final class StatusCheck {
	public static void request() {
		Scheduler.doAsync(() -> {
			String response = Informer.url("https://example.com/api/status", Map.of("X-Client", "example-plugin"));
			Informer.send(Component.text(response));
		});
	}
}
```

Дополнительные overload принимают `Map<String, String>` с заголовками. Они переопределяют заголовки для того же URL из `info.yml`; точное устройство настройки описано в [конфигурациях](Configuration).

## Планировщик

Общий facade `Scheduler` предоставляет async-задачи. Delay и period задаются в Minecraft-тиках; на Velocity один тик преобразуется в 50 миллисекунд.

Начиная с HLib 7.2, `Scheduler.Velocity.doAsyncLaterWithId`, `doAsyncRepeatWithId` и `stop` используют общую блокировку при выделении ID, регистрации и отмене задачи. ID сохраняется локально до вызова планировщика: параллельные и вложенные вызовы не перепривязывают возвращённый ID к чужому `ScheduledTask`. Тело `Runnable` по-прежнему выполняется планировщиком Velocity.

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Scheduler;

public final class Notifications {
	public static int start() {
		Scheduler.doAsyncLater(() -> Informer.send("Прошла одна секунда"), 20L);
		return Scheduler.doAsyncRepeatWithId(() -> Informer.send("Периодическая задача"), 0L, 20L);
	}
}
```

Сохраните `int taskId = Notifications.start()`. Когда периодическая задача больше не нужна, вызовите `Scheduler.stop(taskId)`. Разовая задача с задержкой выполнится независимо от этой отмены.

На Bukkit телепортируйте игрока в основном потоке. Если переход состоялся, через 20 тиков можно отправить подтверждение.

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Scheduler;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class Teleport {
	public static void schedule(Player player, Location location) {
		Scheduler.Bukkit.doSync(() -> {
			if (!player.teleport(location)) return;
			Scheduler.Bukkit.doSyncLater(() -> Informer.send(player, "Готово"), 20L);
		});
	}
}
```

Правила потоков:

- Bukkit API, мир, сущности и инвентари меняйте в main thread.
- SQL, HTTP и файловые операции выполняйте вне main thread.
- Общего `Scheduler.doSync` для Velocity нет.
- Завершившиеся id автоматически не удаляются из внутреннего реестра; отменяйте долгоживущие задачи явно.

## Cooldown

`Cooldowner` принимает `net.dehasher.hlib.api.CooldownKey`: `name()` задаёт стабильный идентификатор типа, `isStrict()` - необходимость сохранения в MySQL. Создайте собственный каталог `data.Cooldown` в плагине, как собственный `Table implements MySQLTable`. В HLib остаются только служебные `net.dehasher.hlib.data.Cooldown.SYSTEM_COMMAND` и `net.dehasher.hlib.data.Cooldown.HLIB_PERFORMANCE`.

```java
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Cooldowner;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.api.CooldownKey;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import java.util.concurrent.TimeUnit;

public enum Cooldown implements CooldownKey {
	EXAMPLE_ACTION;

	@Override
	public boolean isStrict() {
		return false;
	}

	public boolean tryStart(Player player) {
		String key = Cooldowner.key("example", player.getUniqueId().toString());
		long millis = Cooldowner.getTimeLeft(key, this, TimeUnit.MILLISECONDS);
		if (millis > 0) {
			long seconds = (millis + 999) / 1000;
			Informer.send(player, Color.component(
					"<red>Подождите <seconds> сек.", Placeholder.unparsed("seconds", Long.toString(seconds))
			));
			return false;
		}
		Cooldowner.start(key, this, 10L);
		return true;
	}
}
```

В начале обработчика действия проверьте `if (!Cooldown.EXAMPLE_ACTION.tryStart(player)) return;`. При первом вызове метод установит задержку на десять секунд. При повторном вызове до её истечения игрок увидит остаток времени с округлением вверх. Так даже за полсекунды до конца в сообщении останется одна секунда.

Если достаточно проверить наличие задержки, используйте `Cooldowner.inCooldown(key, type)`. Запускайте задержку явно через `Cooldowner.start(key, type, seconds)`. Ключ хранилища состоит из переданного имени и `type.name()`, разделённых `Tools.getLineSeparator()`. Java-класс enum не входит в ключ: одинаковое имя типа из разных каталогов при одинаковом имени объекта разделяет одну задержку. Для независимых действий выбирайте уникальные имена типов или добавляйте namespace своего плагина в ключ. Сохраняйте `name()` при переносе типа, если нужно продолжить существующую задержку. Завершение сессии должно удалять принадлежащие ей ключи через `remove`.

Индивидуальные механизмы используют префикс плагина-владельца: для библиотеки это `HLIB_`, для нейтрального примера плагина Example - `EXAMPLE_`. Общие механизмы, независимые от конкретного плагина, используют `SYSTEM_`, например `SYSTEM_COMMAND`. Семейство `REQUESTOR_*` сохраняет свой базовый префикс без добавления имени плагина. Если тот же ключ используется другим плагином, его локальный каталог сохраняет исходное имя: замена префикса именем текущего потребителя создаст отдельную задержку. Эти правила относятся к `CooldownKey.name()`, а namespace переданного имени объекта остаётся отдельной частью ключа.

Перегрузки `start` и `getTimeLeft` принимают `TimeUnit`, в том числе `MILLISECONDS`. Перевод остатка в секунды округляется вниз: для проверки короткой задержки используйте `inCooldown` или остаток в миллисекундах. `remove(name, type)` очищает только указанный ключ и тип. Для локальных типов с `strict == false` эти операции не обращаются к БД.

Хранилище потокобезопасно, но последовательность `inCooldown` → `start` не является одной атомарной операцией. Если один ключ используется несколькими потоками, защищайте такую последовательность общей блокировкой вызывающего кода.

Для strict-типов сначала зарегистрируйте пул через `Tools.setMysqlInstance(...)` и вызовите `Cooldowner.initMySQL()`. Инициализация асинхронна; её готовность отдельным callback не сообщается. Служебные типы библиотеки работают без базы.

`Requestor` также принимает `CooldownKey`. Его адресный поиск использует имена участников и `type.name()`, а `getRequests(type)` выбирает запросы с тем же объектом типа. Передавайте одну и ту же enum-константу при создании и выборке запроса. Повторный `createRequest` с тем же ключом возвращает действующую заявку с её исходным сроком и обработчиком.

Срок задаётся через `TimeUnit`. Планировщик получает целые тики по 50 мс с округлением вверх. Например, 51 мс дают 2 тика, 30 секунд - 600 тиков. `accept()` завершает заявку без вызова обработчика. При `cancel()` или истечении срока заявка удаляется перед асинхронным вызовом обработчика. Повторное завершение и запоздалый таймер старой заявки не затрагивают новую заявку с тем же ключом.

## Предметы

`ItemBuilder.create(Material)` создаёт шаблон предмета из выбранного Bukkit-материала. Вариант `ItemBuilder.create()` начинает с `Material.STONE`. Задайте свойства цепочкой вызовов и завершите её методом `build(player)`, чтобы получить `ItemStack` с персональными подстановками в имени и описании. Для предмета без привязки к игроку используйте `build()`.

```java
import net.dehasher.hlib.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.util.List;

public final class DiamondMenu {
	public static List<ItemStack> icons(Player player) {
		ItemBuilder diamond = ItemBuilder.create(Material.DIAMOND)
				.setName("<aqua>Редкий алмаз")
				.setLore(List.of("<gray>Владелец: <papi:player_name>"))
				.setGlowing(true)
				.addNBT("example-item", true);
		ItemStack item = diamond.build(player);
		ItemStack bundle = ItemBuilder.create(diamond).setAmount(8).build(player);
		return List.of(item, bundle);
	}
}
```

`ItemBuilder.create(diamond)` копирует настройки шаблона. В примере копия даёт стопку из восьми алмазов, а исходный шаблон по-прежнему собирает по одному. `ItemBuilder.create(existingItem)` клонирует существующий `ItemStack`, сохраняет его количество и метаданные и по умолчанию отключает добавление GUI-маркера. Изменения исходного предмета после создания builder не меняют шаблон. Каждый `build` возвращает отдельный предмет; изменение результата не затрагивает следующие сборки и копии builder. Конструкторы остаются закрытыми: используйте фабрики `create`.

Готовые настройки:

| Свойства                           | Методы                                                                                                                                                                |
|------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Материал, количество, прочность    | `setMaterial`, `setAmount`, `setDamage`, `setMaxDamage`, `setMaxStackSize`, `setUnbreakable`                                                                          |
| Название и описание                | `setName`, `setNameComponent`, `setItemName`, `setItemNameComponent`, `setLore`, `setLoreComponents`, `addLore`, `clearName`, `clearLore`                             |
| Чары и атрибуты                    | `addEnchantment`, `removeEnchantment`, `clearEnchantments`, методы stored enchantments, `addAttributeModifier`, `removeAttributeModifiers`, `clearAttributeModifiers` |
| Внешний вид                        | `setGlowing`, `setGlintOverride`, `setRarity`, `setEnchantable`, `setGlider`, `setHideTooltip`, `setTooltipStyle`, методы item flags                                  |
| Модели                             | `setCustomModelData`, `editCustomModelData`, `clearCustomModelData`, `setItemModel`, `clearItemModel`                                                                 |
| Головы                             | `setHeadTexture`, `setHeadProfile`, `setHeadOwner`, `clearHeadProfile`, `setNoteBlockSound`                                                                           |
| Баннеры и щиты                     | `setBaseColor`, `setPatterns`, `addPattern`, `addPatterns`, `removePattern`, `clearPatterns`                                                                          |
| Броня и зелья                      | `setArmorColor`, `setArmorTrim`, `setPotionType`, `setPotionColor`, `addPotionEffect`, `removePotionEffect`, `clearPotionEffects`                                     |
| Фейерверки                         | `setFireworkPower`, `addFireworkEffect`, `setFireworkEffects`, `clearFireworkEffects`, `setFireworkStarEffect`                                                        |
| Книги                              | `setBookTitle`, `setBookAuthor`, `setBookGeneration`, `setBookPages`, `setBookPageComponents`, `setKnowledgeRecipes`                                                  |
| Компасы и карты                    | `setLodestone`, `setLodestoneTracked`, `setMapView`, `setMapColor`, `setMapScaling`                                                                                   |
| Содержимое и остаток использования | `setBundleItems`, `addBundleItem`, `setChargedProjectiles`, `addChargedProjectile`, `setUseRemainder`                                                                 |
| Пользовательские данные            | `setPersistentData`, `removePersistentData`, `editPersistentData`, `addNBT`, `editNBT`                                                                                |

Числовой `setCustomModelData(Integer)` хранится в первом float современного `CustomModelDataComponent`; `null` и значения меньше 1 очищают компонент. `editCustomModelData` позволяет также задать строки, флаги, цвета и несколько чисел. Пустой или отсутствующий `itemModel` очищает модель. `setAmount` принимает положительное количество, включая превышающее размер одной стопки для `give`; `setMaxStackSize` задаёт лимит 1–99 или сбрасывает его через `null`.

`setBaseColor` меняет материал баннера на соответствующий цвет или записывает цвет в `ShieldMeta`. Узоры щита записываются через `BannerMeta`, без изменения блоков мира. `setArmorColor` применим к `LeatherArmorMeta`, включая окрашиваемую экипировку с этим типом метаданных. Для пера и книги `setBookPages` сохраняет обычные строки; для подписанной книги разбирает MiniMessage, а `setBookPageComponents` принимает готовые компоненты.

Строковый material id по-прежнему разрешает пользовательские предметы Nexo при наличии этого плагина. Строковые и boolean `addNBT` относятся к служебному GUI-compound `hlib`; произвольные данные обычного предмета задавайте через PDC или `editNBT`.

Следующий метод создаёт синий баннер с белым крестом и красной рамкой.

```java
import net.dehasher.hlib.ItemBuilder;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.ItemStack;

public final class TeamBanner {
	public static ItemStack create() {
		return ItemBuilder.create(Material.BLUE_BANNER)
				.setGuiItem(false)
				.clearName()
				.addPattern(new Pattern(DyeColor.WHITE, PatternType.CROSS))
				.addPattern(new Pattern(DyeColor.RED, PatternType.BORDER))
				.build();
	}
}
```

Порядок узоров сохраняется. Методы `addPattern` и `addItemFlag` возвращают builder для продолжения цепочки. После смены возвращаемого типа пересоберите потребителей, даже если раньше результат вызова не использовался.

`setHeadTexture(texture)` задаёт текстуру для `PLAYER_HEAD`. Принимаются непустой HEX-хеш любой длины и обоих регистров либо Base64-значение свойства Mojang `textures`. В Base64-форме требуется `textures.SKIN.url` с `http`/`https`, хостом `textures.minecraft.net` и путём `/texture/<HEX>` без порта, данных пользователя, query и fragment. Некорректное значение вызывает `IllegalArgumentException`. Хеш нормализуется в нижний регистр; предмет получает канонический HTTPS URL и UUID, вычисленный из хеша. Поэтому один и тот же хеш в обоих форматах создаёт совместимые для складывания головы. `null` и пустая строка снимают настройку, на других материалах текстура не применяется. `setHeadTexture(uuid, name, texture)` сохраняет заданные UUID и имя профиля; `null` UUID оставляет вычисление по хешу. Копирование builder сохраняет текстуру и параметры профиля. `ItemBuilder.normalizeHeadTexture(value)` выполняет ту же проверку без создания предмета и возвращает нормализованный HEX-хеш; для `null` и пустой строки возвращает `""`. Метод подходит для проверки настроек и подготовки текстуры виртуального блока. Проверка не выполняет запрос и не подтверждает наличие изображения.

```java
import net.dehasher.hlib.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class DecorativeHead {
	public static boolean give(Player player, String textureHash) {
		return ItemBuilder.create(Material.PLAYER_HEAD)
				.setGuiItem(false)
				.setHeadTexture(textureHash)
				.setName("<gold>Декоративная голова")
				.give(player);
	}
}
```

`setHeadProfile(UUID, name, textures)` устанавливает исходное Base64-свойство `textures` без нормализации или потери остальных полей JSON. `Bukkit.createProfileExact` сохраняет переданные UUID и имя даже при совпадении UUID с онлайн-игроком. Для `null` UUID случайное значение выбирается один раз при настройке builder; пустое имя заменяется на `null`, пустая или отсутствующая текстура - на строку `"null"`, как в прежнем API. Для удаления профиля есть `clearHeadProfile()`.

`setHeadProfile(PlayerProfile)` принимает готовый Paper-профиль; `setHeadOwner(OfflinePlayer)` задаёт владельца. Текстуры каталога удобно передавать через `setHeadTexture`, а полученное от сервиса полное свойство профиля - через `setHeadProfile`. Прежний `Tools.headModify` удалён: замените его цепочкой builder и пересоберите использующий библиотеку плагин.

### Универсальные редакторы

Для свойств, которым не нужен отдельный короткий метод, доступны fluent-редакторы:

| Метод                                                   | Область изменения                                                                             |
|---------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `editItem(Consumer<ItemStack>)`                         | Весь собранный предмет через API Paper                                                        |
| `editMeta(Consumer<ItemMeta>)`                          | Общие метаданные                                                                              |
| `editMeta(Class<M>, Consumer<M>)`                       | Метаданные нужного типа, например `BookMeta`, `MapMeta`, `ArmorMeta`                          |
| `editBlockState(Class<B>, Consumer<B>)`                 | Состояние блока внутри предмета; изменённое состояние записывается обратно в `BlockStateMeta` |
| `editPersistentData(Consumer<PersistentDataContainer>)` | Типизированные пользовательские данные PDC                                                    |
| `editNBT(Consumer<ReadWriteNBT>)`                       | Произвольные пользовательские NBT-данные предмета                                             |
| `editComponents(Consumer<ReadWriteNBT>)`                | Компоненты предмета через NBT API                                                             |
| `setData`, `unsetData`, `resetData`                     | Типизированные Paper data components; удаление компонента или возврат значения материала      |

```java
import net.dehasher.hlib.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.persistence.PersistentDataType;

public final class RewardBox {
	public static ItemStack pack(ItemStack armor, ArmorTrim trim, NamespacedKey itemKey) {
		ItemStack reward = ItemBuilder.create(armor)
				.editMeta(ArmorMeta.class, meta -> meta.setTrim(trim))
				.editPersistentData(data -> data.set(itemKey, PersistentDataType.STRING, "reward"))
				.build();
		return ItemBuilder.create(Material.SHULKER_BOX)
				.setGuiItem(false)
				.clearName()
				.editBlockState(ShulkerBox.class, box -> box.getInventory().setItem(0, reward.clone()))
				.build();
	}
}
```

Редакторы выполняются при каждой сборке; они получают данные отдельного результата. Стандартные списки, массивы PDC, вложенные контейнеры, переданные профили и предметы сохраняются снимками; для собственного `PersistentDataType` с неизвестным библиотеке изменяемым complex value используйте неизменяемое значение или создавайте его внутри callback. Захваченное callback внешнее изменяемое состояние остаётся ответственностью вызывающего кода: не сохраняйте выдаваемые метаданные/NBT handles для последующей работы. Билдер не выполняет `BlockState.update()` и не меняет блок мира.

Data components дают доступ в том числе к еде, расходуемым предметам, инструментам, экипировке и свойствам, отсутствующим в `ItemMeta`. Это API конкретной версии Paper, поэтому при переходе на другую версию сервера нужна проверка используемых типов. [Paper: data components](https://docs.papermc.io/paper/dev/data-component-api/)

`setGuiItem(false)` отключает создание служебного NBT compound GUI вместе со всеми значениями `addNBT` внутри него; по умолчанию флаг включён, прежнее поведение меню сохраняется. Для обычных предметов и выдачи игроку явно отключайте этот флаг: плагины могут запрещать хранение предметов с GUI-маркером. `clearName()` оставляет исходное имя материала вместо пустого пользовательского названия; обычный `setName` по-прежнему игнорирует `null`. Копирование builder сохраняет обе настройки. `setGuiItem(false)` не удаляет GUI-маркер, уже находящийся в исходном `ItemStack`.

`canGive(player)` и `give(player)` вызываются в основном потоке. Каждый вызов собирает предмет для игрока и рассчитывает размещение полного количества в копии `PlayerInventory.getStorageContents()`: сначала дополняет похожие стопки, затем занимает свободные ячейки. Лимит каждой стопки - минимум лимита предмета и инвентаря. Броня и вторая рука не участвуют. Если полного места нет, оба метода возвращают `false`, инвентарь не изменяется. `give` применяет готовый снимок одним `setStorageContents`; выбрасывания остатков в мир нет. Пустой предмет и неположительный лимит возвращают `false`. Между отдельными вызовами `canGive` и `give` состояние может поменяться, поэтому проверяйте результат выдачи. Экономику и компенсации API не выполняет.

NBT API версии `{{dependency_version_itemnbt}}` включён в HLib. PlaceholderAPI для сборки обычного предмета не обязателен; он используется только для подстановок в material, имени и lore, если установлен.

Операции изменения выполняются в порядке вызовов, затем добавляется GUI-compound, если он включён. Последующая запись одного свойства заменяет предыдущую; универсальные редакторы видят результат предшествующих операций. `getName`/`getLore` отражают строковые шаблоны, а не произвольные изменения из callback; `getLore` возвращает неизменяемый снимок. У `create(ItemStack)` эти геттеры изначально возвращают `null` и пустой список: исходные Adventure-компоненты сохраняются в самом предмете и не преобразуются обратно в шаблон. Материал выбирается до применения настроек: шаблон можно подготовить до окончательного `setMaterial`. Совместимость типизированных редакторов с итоговым `ItemMeta` проверяется при `build`; неподходящий тип вызывает `IllegalArgumentException`. Старые накапливающиеся флаги potion/armor/banner/shield удалены.

Для optional custom item предусмотрен `setMaterial("namespace:id", player, Material.EMERALD)`: если идентификатор не разрешился в Nexo или Bukkit Material, либо строка пуста, используется указанный fallback. Это относится и к Nexo ID без namespace. `null` fallback означает `STONE`; overload без явного fallback также использует `STONE`. Обычные Bukkit material names дополнительно валидируйте при чтении настройки.

`hideItemFlags(true)` скрывает все доступные `ItemFlag`, включая атрибуты. `setGlowing(true)` включает нативный glint override без добавления технического зачарования; `false` снимает принудительное свечение и сохраняет естественный блеск настоящих чар. Для явного скрытия блеска используется `setGlintOverride(false)`. В [инвентарном меню](Menus) можно передать builder прямо в `item` или `button`. Меню собирает предмет для своего игрока и обрабатывает действия со слотами. Правила использования предметов в игровом мире задаёт вызывающий плагин.

## Время и числа

### Длительность

`net.dehasher.hlib.DateTimeFormatter.format(3_661L)` принимает длительность в секундах и возвращает строку. Метод `DateTimeFormatter.getMillisFromCustomString("15m")` вернёт 900 000 миллисекунд. При неверном формате результат равен `null`.

Поддерживаются суффиксы `s`, `m`, `h`, `d`, `w`, `y`. Месяц в форматтере считается как 30 дней, год - 365 дней. Форматирование ориентировано на русские строки из `info.yml`.

### Короткие числа

`ShortNumbersFormatter.format(1_250_000L)` возвращает строку с подходящим суффиксом.

Суффиксы настраиваются в `short-numbers-suffixes` файла `info.yml` из data directory HLib. На Paper/Bukkit типичный путь - `plugins/HLib/info.yml`. Деление целочисленное: дробная часть отбрасывается.

### Безопасный parsing

`Tools.parseInt`, `parseLong`, `parseDouble` и похожие методы возвращают `0` при любой ошибке. Используйте их только там, где нулевое значение допустимо; для валидации пользовательского ввода лучше применить обычный parser с обработкой исключения.

`data.CompiledPattern.DASHED_IDENTIFIER_32.matches(value)` проверяет полное совпадение идентификатора из 1–32 символов: строчные ASCII-буквы `a–z`, цифры `0–9` и дефис `-`.

### Общие регулярные выражения

`data.CompiledPattern` хранит один заранее скомпилированный `Pattern` на константу. Новые фиксированные выражения добавляйте в этот каталог, а подходящие существующие используйте напрямую: локальные поля `Pattern` и повторная компиляция того же литерала не нужны. Динамические выражения из настроек остаются динамическими. `matches` проверяет всю строку, `find` ищет первое совпадение, `matcher` создаёт отдельный `Matcher` для вызова; сам `Matcher` нельзя разделять между потоками.

`LEGACY_TEXT_FORMAT_TOKEN` находит один элемент исходного оформления. Это короткий код (`&d`, `§d`), RGB (`&#RRGGBB`, `§#RRGGBB`, `{#RRGGBB}`, `&x&f&f&0&0&0&0`) или целый градиент. Именованная группа `gradient` заполнена только для градиента. В записи Mojang требуется шесть пар «маркер + hex-цифра». Маркеры `&` и `§` можно смешивать.

`SECTION_SIGN_FORMAT_CODE` находит управляющий код в строке с маркером `§`. Составной RGB распознаётся целиком. Группа `styleReset` выделяет цвет, RGB или `§r`, которые сбрасывают прежние начертания. При очистке строки удаляется и одиночный маркер `§x`.

Например, `CompiledPattern.CONFIG_IDENTIFIER.matches("winter_shop")` вернёт `true`. Вызов `CompiledPattern.CART_PLACEHOLDER.matcher("give <player> diamond")` создаст `java.util.regex.Matcher`. После успешного `matcher.find()` вызов `matcher.group(1)` вернёт `"player"`.

| Константа                | Контракт                                                                                                                                                                                                          |
|--------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `CART_PLACEHOLDER`       | Тег с именем из строчных ASCII-букв, цифр и подчёркиваний, при необходимости с числовым индексом после двоеточия. Группа 1 содержит аргумент без скобок                                                           |
| `COMMAND_ARGUMENT`       | Один или более символов: Unicode-буквы и числа, `_:.+/@%&=,-`; пробелы и скобки запрещены. Это проверка аргумента команды, не shell escaping и не замена `FAWE_COMMAND_CHARACTERS`                                |
| `AI_HTML_TAG`            | Только `b`, `strong`, `i`, `em`, `s`, `del`, `u`, `code`, `kbd`, `br`; ASCII case-insensitive через `(?i)`. Группы 1/2/3: закрывающий `/`, имя тега, завершающий `/`; разрешён пробел перед последним `/` или `>` |
| `HTML_ENTITY`            | Числовая десятичная, числовая HEX или именованная entity с `&` и `;`; синтаксический поиск без проверки существования имени и декодирования                                                                       |
| `BLOCK_SEGMENT_AMOUNT`   | `segment_amount=` и одна или более ASCII-цифр; `group(1)` содержит число. Поддерживает чтение и `matcher(...).replaceFirst(...)`                                                                                  |
| `CONFIG_IDENTIFIER`      | 1–64 символа: строчные ASCII-буквы, цифры, `_` и `-`; отличается от `DASHED_IDENTIFIER_32` длиной и разрешённым подчёркиванием                                                                                    |
| `MINECRAFT_RELEASE`      | Числовой релиз Java Edition из двух или трёх частей. Группа 1 содержит номер без патча. Используется для новых версий вне каталога.                                                                               |
| `MINECRAFT_TEXTURE_HASH` | Непустая последовательность ASCII HEX-символов `0–9a–fA–F` без ограничения длины; синтаксис идентификатора текстуры Minecraft, без проверки наличия изображения                                                   |
| `HEX_64_LOWERCASE`       | Ровно 64 ASCII HEX-символа `0–9a–f`, только нижний регистр                                                                                                                                                        |
| `HEX_64`                 | Ровно 64 ASCII HEX-символа `0–9a–fA–F`, оба регистра                                                                                                                                                              |
| `NAMESPACED_KEY`         | Непустые namespace и path через `:`; namespace допускает `a–z0–9._-`, path дополнительно `/`                                                                                                                      |
| `CHAT_WEB_LINK`          | Кандидат HTTP(S)-адреса с ASCII-хостом либо домена без схемы, необязательными портом, путём, query и fragment. Поиск по видимому тексту; `Informer` отдельно проверяет URI, порт и завершающую пунктуацию         |

Разные ограничения не объединяются ради похожего текста: `HEX_64` не заменяет `HEX_64_LOWERCASE`, `CONFIG_IDENTIFIER` не расширяет `DASHED_IDENTIFIER_32`. Для имени игрока используется существующий `PLAYER_NAME` с 3–16 ASCII-буквами, цифрами или `_`. Обращайтесь к константам по имени. При переходе на 8.5 обновите обращения к переименованным полям и пересоберите потребителя; порядковый номер элемента зависит от версии каталога.

## Геолокация IP

`Tools.getGeo(String)` и `Tools.getGeo(InetAddress)` возвращают `data.Geo` либо `null`, когда база ещё недоступна, адрес неверен или в базе нет записи. Строковый overload принимает только IPv4/IPv6 и не выполняет DNS-запросы. `Geo` - record с компонентами `countryCode`, `country`, `region`, `city`, `latitude`, `longitude`. Названия локализованы согласно `Info.GeoIP.locale` с fallback на английский; отсутствующие названия - пустые строки, координаты могут быть `null`. IP-геолокация приблизительна.

HLib сам открывает сохранённый `GeoLite2-City.mmdb` при загрузке и асинхронно скачивает свежую копию при каждом запуске. Lookup читает общий потокобезопасный reader в памяти и не обращается к сети. Загружаемый файл ограничен 256 MiB и проверяется как GeoLite2-City до замены; при неудаче сохраняется прежняя рабочая база. На первом запуске до завершения скачивания API может вернуть `null`. При выключении HLib загрузка отменяется и reader закрывается.

Перед скачиванием HLib удаляет оставшиеся от предыдущих запусков обычные файлы `.GeoLite2-<число>.mmdb` в каталоге плагина; основная база, символические ссылки, каталоги и файлы с другими именами не затрагиваются. При выключении после отмены загрузки и закрытия HTTP-соединения HLib ожидает завершения задачи до 45 секунд, чтобы она успела удалить текущий временный файл. Прерывание ожидающего потока не отменяет очистку; флаг прерывания восстанавливается после ожидания. Если процесс завершён аварийно, оставшиеся временные файлы очищаются при следующем запуске.

По умолчанию используется существующий источник проекта `{{url_site}}/libs/files/GeoLite2-City.mmdb`; HLib не требует license key и не гарантирует свежесть самого внешнего источника. Официальные загрузки MaxMind требуют аккаунт и ключ: [GeoLite documentation](https://dev.maxmind.com/geoip/geolite2-free-geolocation-data/). HLib не обходит требования официального сервиса и не содержит чужих учётных данных.

## Мир, игроки и опыт

Следующие операции используют Bukkit/Paper API:

| Класс        | Назначение                                                                             |
|--------------|----------------------------------------------------------------------------------------|
| `Locationer` | центр блока, направления, 2D-дистанция и повороты `BlockFace`                          |
| `Experience` | total experience и расчёт опыта уровня                                                 |
| `Vector3D`   | конструкторы из `Location` и `Vector`; арифметические операции возвращают новый вектор |
| `Tools`      | ближайшие блоки/игроки/сущности, damager, target player, UUID и skin data              |

Проверяйте `null`, совпадение миров и правильный поток. `Tools.getNearbyBlocks` возвращает куб, а не сферу.

## Переводы Minecraft

При запуске Bukkit-плагина вызовите `Translator.init()`. Метод асинхронно загружает файлы локализации Minecraft. Чтобы получить название алмаза на языке игрока, используйте `Translator.getMaterialName(Material.DIAMOND, player)`.

Кроме `getMaterialName(...)`, доступны `getBlockName(...)`, `getName(...)` для translation key и overload с явным `Locale`. По умолчанию используется `Locale.US`, для игрока - его locale.

Готовность не возвращается через `Future` или callback. До завершения загрузки метод может вернуть translation key. Инициализация запрашивает manifest по адресу `{{url_repos}}/minecraft/version_manifest.json`; наличие файлов в `plugins/HLib/lang` не отменяет этот сетевой запрос. Используйте перевод Minecraft только на Bukkit/Paper.

## Базовые классы команд

`HCommandBukkit`, `HCommandVelocity`, `HCommandAnimatedBukkit` и `HCommandPreflight` находятся в `net.dehasher.hlib.api.command`. Обновите импорты и пересоберите потребителей; адаптеров по прежнему пути нет. Перенос пакета сохраняет методы, конструкторы и поведение команд.

`HCommandBukkit`, `HCommandVelocity` и `HCommandAnimatedBukkit` не являются универсальным command framework:

- Создание объекта не регистрирует команду в платформе.
- Конструктор принимает `PermissionNode permission, String name, List<String> aliases, int cooldown, int limit`. Право передаётся явно и независимо от имени команды и aliases; `null` отклоняется.
- Bukkit-конструктор изменяет список aliases, поэтому `List.of(...)` использовать нельзя.
- Lifetime-limit автоматически не сбрасывается.
- На Velocity базовый `execute(invocation)` после проверки права, cooldown и лимита вызывает `run(invocation)`. Переопределяя `execute`, передайте управление через тот же метод: он очищает аргументы игрока от обращений к PlaceholderAPI и прекращает выполнение при отказе. Консоль передаёт исходные аргументы.
- Сообщения об отсутствии права, cooldown и лимите из `StorageController` по умолчанию пустые. Их задаёт использующий библиотеку плагин через `setNoPermMessage`, `setCommandCooldownMessage` и `setCommandLimitMessage`; для времени cooldown используется `<time>`.

`net.dehasher.hlib.api.PermissionNode` описывает строковое право через `getValue()` и политику обхода через `isAdminSkip()`. Создавайте собственный `data.Permission implements PermissionNode` с константами, которые использует ваш плагин. Один строковый node может присутствовать в разных каталогах. Общий список прав потребителей в библиотеке отсутствует; `net.dehasher.hlib.data.Permission` содержит только четыре права собственных механизмов HLib и её интеграции CMI. Контракты `PermissionNode`, `CooldownKey` и `MySQLTable` находятся в общем пакете `net.dehasher.hlib.api`.

```java
import net.dehasher.hlib.api.PermissionNode;

public enum Permission implements PermissionNode {
	EXAMPLE_COMMAND_ACTION,
	EXAMPLE_FEATURE;

	@Override
	public String getValue() {
		return switch (this) {
			case EXAMPLE_COMMAND_ACTION -> "example.command.action";
			case EXAMPLE_FEATURE -> "example.feature";
		};
	}

	@Override
	public boolean isAdminSkip() {
		return this == EXAMPLE_FEATURE;
	}
}
```

`Tools.registerCommand(plugin, command, aliases, cooldown, limit)` создаёт команду через конструктор `(String name, List<String> aliases, int cooldown, int limit)` без объекта плагина. Конкретный подкласс сам передаёт своё право в базовый конструктор. Аргумент `plugin` у регистратора сохраняется: он определяет classloader и пакет по умолчанию, владельца команды Velocity и namespace регистрации Bukkit. Конструктор с прежним первым аргументом `Object plugin` больше не поддерживается; обновите сигнатуры своих команд вместе с библиотекой.

В подклассе команды вызовите `super(Permission.EXAMPLE_COMMAND_ACTION, name, aliases, cooldown, limit)`. `getPermissionNode()` возвращает переданный типизированный узел, `getPermission()` - его строковое значение. Узел команды неизменяем; Bukkit `setPermission(String)` принимает только прежнее значение, попытка заменить его вызывает `IllegalArgumentException`. Для проверок прав и подсказок можно использовать `Tools.isPerm(sender, getPermissionNode())`.

`Tools.isPerm` принимает любой `PermissionNode` и сохраняет прежнюю семантику: консоль разрешена, `null`-игрок запрещён, затем проверяется node с необязательными суффиксами. Флаг `isAdminSkip == true` запрещает fallback через `info.yml` → `admins`; при `false` он доступен, если обычная проверка не дала право. `null` вместо узла у игрока означает только проверку списка `admins`. Константы не регистрируют права в Bukkit и не задают права по умолчанию. Сохраняйте строковый node, а не порядковый номер enum; поиск строки в локальном каталоге, если он нужен, реализует сам плагин.

Для офлайн-игрока можно передать в `Tools.isPerm` объект `LuckPermsHook.Permissions`. Права проверяются через предоставленный предикат, а суффиксы и обработка `admins` / `isAdminSkip` такие же, как при проверке игрока. [Загрузка через LuckPerms](Integrations#luckperms) блокирует поток, поэтому выполняйте её асинхронно.

Общий каталог прав потребителей и `Cooldowner.Type` удалены. Переведите свои каталоги на интерфейсы из `net.dehasher.hlib.api`, передавайте право вместо объекта плагина в конструктор команды и пересоберите потребителей вместе с обновлённой HLib; старые бинарные сигнатуры и классы контрактов по прежним путям не сохраняются.

`HCommandBukkit.execute(...)` возвращает фактический результат `run(...)`: `false` сохраняет отказ команды, `true` означает принятую командой операцию. Счётчик использования и cooldown обновляются только при `true`. Прежняя реализация всегда возвращала `true` после `run` и скрывала отказ обработчика. Это не подтверждает завершение внутренней асинхронной задачи стороннего плагина. Штатный Bukkit `dispatchCommand` также не сохраняет результат `Command.execute`; для его проверки вызывающая сторона на основном потоке разрешает зарегистрированный `Command`, проверяет доступность владельца и вызывает `execute` напрямую.

### Предварительная проверка команд

`net.dehasher.hlib.api.command.HCommandPreflight` и `HCommandBukkit.canExecute(sender, alias, arguments)` добавлены в HLib `6.24`. Базовый `canExecute` возвращает `true`; подкласс команды переопределяет его для проверки доменных условий без запуска команды, оплаты или изменения игрового состояния. При отказе реализация может сообщить причину нужному адресату и вернуть `false`. `HCommandPreflight` не отправляет сообщения и не выполняет команды.

Потребитель на основном потоке вызывает `HCommandPreflight.prepare(sender, commands)`. Пробелы по краям и один начальный `/` убираются; label приводится к нижнему регистру, а аргументы делятся по одиночному пробелу с сохранением пустых аргументов между пробелами, как при Bukkit dispatch. Для каждой строки сохраняются объект реально зарегистрированной команды, label и неизменяемый список аргументов. Внешние изменения исходного списка команд не меняют подготовленную проверку.

`Prepared.check()` также требует основной поток и возвращает `ALLOWED`, `DENIED` или `UNAVAILABLE`. Пустой список команд, неизвестная или пустая команда, замена объекта команды и отключённый владелец `PluginIdentifiableCommand` дают `UNAVAILABLE`. Для команд типа `HCommandBukkit` вызывается `canExecute`; первый `false` даёт `DENIED`. Каждый вызов получает отдельный массив аргументов, поэтому реализация не меняет аргументы повторной проверки. Если отказов нет, результат - `ALLOWED`. Исключения `canExecute` передаются вызывающему коду без подавления.

Проверяйте результат до списания и снова на основном потоке после подтверждённой асинхронной оплаты, непосредственно перед первым внешним действием. При отказе до первой попытки команды потребитель может выполнить одну компенсацию; сообщения об общей недоступности и обработку ошибок также определяет потребитель. `HCommandPreflight` не резервирует призы или ресурсы, не проводит оплату и не делает список произвольных команд атомарной транзакцией. Для других Bukkit-команд `ALLOWED` означает только неизменность регистрации и включённость владельца, если он доступен через `PluginIdentifiableCommand`. Доменную проверку предоставляет сама команда через `canExecute`; обычные проверки прав, cooldown и лимита внутри `HCommandBukkit.execute` остаются на этапе выполнения и отдельно не запускаются.

## Другие специализированные классы

| Класс            | Когда использовать                                                                  |
|------------------|-------------------------------------------------------------------------------------|
| `Requestor`      | временные запросы с однократным завершением и сроком в заданных единицах `TimeUnit` |
| `Performance`    | локальные метрики и обмен через Redis; CPU/TPS/MSPT через Spark                     |
| `data.HPlayer`   | собственный числовой ID и имя игрока в SQL; требуется явная инициализация           |
| `StringRepairer` | удаление bidi и RTL-диапазонов; не для multilingual chat                            |
| `Console`        | упрощённый Bukkit sender с безусловными правами, не полная консоль                  |

Подробные ограничения этих классов приведены в [каталоге API](API-Reference) и разделе [решения проблем](Building-and-Troubleshooting).

`Performance.init()`, периодические вызовы `Performance.update()`, `Translator.init()` и инициализацию SQL-моделей запускает использующий библиотеку плагин. HLib не включает эти подсистемы автоматически.

## Минимальная версия и NMS

Bukkit/Paper-путь рассчитан на Java 25. В `BukkitVersion` каждому релизу Java Edition соответствует своя константа. Например, `parse("1.11")` и `parse("1.11.0")` возвращают `v1_11_0`. У `v26_1_0` метод `asPatch()` возвращает `"26.1"`, а `name()` даёт готовое имя пакета `"v26_1_0"`. Метод `parse` также принимает имя константы и строку Bukkit вида `1.21.11-R0.1-SNAPSHOT`. Неизвестная версия даёт `null`.

### Версия сервера

`BukkitVersion.current()` определяет релиз по `Bukkit.getMinecraftVersion()`. На прокси или при неизвестном релизе результат равен `null`. На Paper вызывайте метод после инициализации Bukkit. Флаг `isSupported()` относится только к серверу. Он включён у `v1_21_11` и `v26_4_1`. Метод `requireSupported()` возвращает один из этих релизов или выбрасывает `UnsupportedOperationException` до загрузки адаптера.

Сохраните результат в переменной `BukkitVersion server = BukkitVersion.requireSupported();`. Номер протокола доступен через `server.getProtocol()`, формат пакета ресурсов через `server.getPackFormat()`. Методы для вывода версии возвращают строки.

| Константа  | `asMajor()` | `asMinor()` | `asPatch()` |
|------------|-------------|-------------|-------------|
| `v1_21_11` | `"1"`       | `"1.21"`    | `"1.21.11"` |
| `v26_1_0`  | `"26"`      | `"26.1"`    | `"26.1"`    |
| `v26_4_1`  | `"26"`      | `"26.4"`    | `"26.4.1"`  |

В HLib 10.1 методы форматирования перенесены в сам enum. При переходе с предыдущей версии замените обращения к удалённым `CurrentVersionInfo`, `Tools.getBukkitVersionAsMajor()`, `Tools.getBukkitVersionAsMinor()` и `Tools.getBukkitVersionAsPatch()` на методы релиза и пересоберите плагин. Для полной строки релиза используйте `asPatch()`. Нулевой патч сохраняется в `name()`.

Если нужна строка версии даже для будущего релиза, вызывайте `BukkitVersion.currentAsPatch()`. Например, для ещё не внесённой в каталог версии `26.5.0` он вернёт `"26.5"`, а `current()` вернёт `null`. На Velocity и для строк вида `26.4.1-rc-1` оба метода возвращают `null`. `Translator.init()` берёт эту строку для выбора языкового манифеста. При отсутствии номера загрузка не планируется.

Для проверки минимальной версии сервера используйте `Tools.requireBukkitVersion(...)`. В начале метода без возвращаемого значения проверка `if (!Tools.requireBukkitVersion(BukkitVersion.v26_1_0)) return;` остановит выполнение на версиях Paper ниже 26.1.

Сравнение учитывает патч и работает с новыми числовыми релизами вне каталога. Версия 26.4 проходит проверку на минимум 26.1, хотя `v26_4_0.isSupported()` возвращает `false`. На Paper без числовой версии результат равен `false`. На Velocity `Tools.requireBukkitVersion(...)` всегда возвращает `true`.

Если пакеты адаптеров названы по релизам, подставляйте `name()` и используйте загрузчик плагина, которому принадлежат классы. Пример для `<пакет плагина>.nms.<релиз>.Paper<имя интерфейса>` с публичным конструктором без аргументов.

```java
import net.dehasher.hlib.data.BukkitVersion;

public final class AdapterLoader {
	public static <T> T loadAdapter(Class<?> plugin, Class<T> type) throws ReflectiveOperationException {
		BukkitVersion server = BukkitVersion.requireSupported();
		String name = plugin.getPackageName() + ".nms." + server.name() + ".Paper" + type.getSimpleName();
		return plugin.getClassLoader().loadClass(name).asSubclass(type).getConstructor().newInstance();
	}
}
```

Для интерфейса `Bridge` в плагине из пакета `example` этот код на Paper 1.21.11 загрузит `example.nms.v1_21_11.PaperBridge`. Если конструктор принимает аргументы, передайте их типы в `getConstructor(...)`, а значения в `newInstance(...)`.

### Протокол клиента и формат пакета ресурсов

`getProtocol()` возвращает один `int`. Обратный поиск учитывает точные совпадения. `versionsForProtocol` возвращает неизменяемый список в порядке выхода, `parseProtocol` выбирает последний релиз из него. Для неизвестного номера результаты равны пустому списку и `null` соответственно. Например, номер 775 встречается у 26.1, 26.1.1 и 26.1.2. Номер 47 совпадает даже у 1.4.2 и всей ветки 1.8. В список также попадают серверные выпуски, например 1.0.1 для протокола 22. По одному номеру нельзя подтвердить точный патч клиента или выбрать серверный адаптер.

Вызов `BukkitVersion.versionsForProtocol(775)` вернёт все три релиза, а `BukkitVersion.parseProtocol(775)` выберет `v26_1_2`. Формат пакета ресурсов конкретного релиза можно получить через `BukkitVersion.v26_3_0.getPackFormat()`.

`getPackFormat()` возвращает формат пакета ресурсов. Для релизов до 1.6.1 отсутствие формата обозначается `PackFormat(0, 0)`. У `PackFormat` две целочисленные части. Для 26.3 это `major() == 97` и `minor() == 1`. У 1.21.11 протокол 774 и формат 75.0, у 26.4.1 протокол 779 и формат 104.0. При выводе через `toString()` нулевая младшая часть опускается.

Каталог охватывает 106 релизов от 1.0.0 до 26.4.1. Список сверен с [манифестом Mojang](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) с учётом серверного выпуска [1.0.1](https://minecraft.wiki/w/Java_Edition_1.0.1), релиза [1.5](https://minecraft.wiki/w/Java_Edition_1.5) и исключения предварительной версии [1.7.3](https://minecraft.wiki/w/Java_Edition_1.7.3). Источники данных о [протоколах](https://github.com/PrismarineJS/minecraft-data/blob/master/data/pc/common/protocolVersions.json), [форматах ресурсов](https://minecraft.wiki/w/Tutorial:Creating_a_resource_pack) и [метаданных релизов с 1.14](https://raw.githubusercontent.com/misode/mcmeta/summary/versions/data.json).

### Ревизии CraftBukkit

PacketEventsHook использует современный протокол через нативные типы PacketEvents. Поддержка конкретных клиентских подключений зависит от сетевого стека сервера.

`NMS.VERSION` хранит ревизию CraftBukkit. На поддерживаемом сервере `server.asMinor()` задаёт ветку поиска `CraftWorld`. Если подходящего класса нет или версия не поддерживается, результат равен `UNKNOWN`. На Paper 1.21.11 штатный classloader преобразует reflection-имя `v1_21_R7.CraftWorld` в актуальный класс без версии в пакете.

Константы эффектов, частиц, зачарований и типов сущностей, а также обёртка `NMS.Inventory` удалены: потребители вызывают `PotionEffectType`, `Particle`, `Enchantment`, `EntityType` и `InventoryView` напрямую. Например, `ItemsController.toggleGlowing` использует `Enchantment.LUCK_OF_THE_SEA`, а чтение предмета по raw slot выполняется через `view.getItem(slot)` с прежними параметрами. `NMS.getSound` и `NMS.Packets` сохранены. `AttributeController` возвращает типизированные `Attribute` и `AttributeInstance` из Registry.

Профили голов настраиваются через `ItemBuilder.setHeadProfile`, `setHeadOwner` и `setHeadTexture`; прежний `Tools.headModify` удалён без адаптера. `Tools.getDamager` получает владельца любого `Projectile`, включая `Firework`, через `getShooter()`: вызывающий код задаёт его через `setShooter()`. Metadata `arrow-firework-shooter` больше не читается. `Performance.gc()` удалён: на поддерживаемых версиях он ничего не выполнял.

Строковые API сообщений и title сохранены; миграция не переводит их в компоненты. `Translator` использует `translationKey()` и актуальный `TranslationStore`; существующие Adventure-компоненты продолжают обрабатываться как компоненты. `Console` реализует обязательный Paper-метод `name()`, сохраняя строковый `getName()`.

`Translator` сохраняет поддержку пользовательских объектов с публичным `getTranslationKey()`; для Paper/Adventure `Translatable` используется типизированный `translationKey()`. `AttributeController` возвращает null для неизвестного или некорректного имени атрибута, пустой Optional для недоступного экземпляра/значения и false, если установка base value отклонена. Переход на типизированный API сохраняет прежний способ обработки таких ошибок.