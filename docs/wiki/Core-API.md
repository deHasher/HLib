# Основной API

Эта страница описывает классы, с которых стоит начинать. Полный перечень публичных классов находится в [каталоге API](API-Reference).

## Цвета и компоненты

Шаблоны сообщений, заголовков, названий и описаний предметов используют MiniMessage. Пишите именованные цвета `<green>`, RGB `<#55ff55>`, градиенты `<gradient:#55ff55:#00aaff>текст</gradient>`. Подсказка и действие задаются вокруг той части текста, к которой они относятся. [Формат MiniMessage](https://docs.papermc.io/adventure/minimessage/format/)

```java
Component message = Color.component(
		"<prefix> <hover:show_text:'<gray>Автор сообщения'><aqua><name></aqua></hover>",
		Placeholder.unparsed("name", playerName)
);
Informer.send(player, message);
```

Импортируйте `net.kyori.adventure.text.minimessage.tag.resolver.Placeholder`. Для буквальных значений, например ников, используйте `Placeholder.unparsed`. Если поле разрешает пользовательские цвета, передайте `Placeholder.component("message", Color.playerComponent(input))`. Заранее построенное сервером оформление передавайте как `Placeholder.component`. Для вычисляемого действия сформируйте `ClickEvent` с проверенным аргументом и передайте его через `Placeholder.styling`. Внутри строкового аргумента `click` MiniMessage хранит команду буквально. Внутри `hover:show_text` можно использовать разрешённые шаблоном теги. [Подстановки MiniMessage](https://docs.papermc.io/adventure/minimessage/dynamic-replacements/)

- `Color.component(template, tags...)` и `Color.setComponent(template)` возвращают компонент. Для Bukkit-получателя `Color.componentFor(player, template, tags...)` также разрешает `<papi:player_name>` и оформительские теги Nexo при наличии этих плагинов.
- `Color.serialize(component)` кодирует готовый компонент в строку MiniMessage. `Color.parse(String)` и `Color.set(String)` возвращают строку MiniMessage.
- `Color.plain(Component)` извлекает простой текст, `Color.clear(String)` сначала разбирает шаблон. `Color.cleanEquals*` сравнивает отображаемый текст.
- `Color.playerComponent(String)` читает разрешённое пользовательское оформление, включая ранее сохранённый текст. Доступны цвета и начертания Minecraft (`&a`, `§l`, `&r`), RGB (`&#ff0000`, `{#ff0000}`, `§x§f§f§0§0§0§0`), градиент `{#ffffff>}текст{#ff0000<}` и косметические теги MiniMessage (цвет, начертание, градиент, радуга, сброс). Ввод игрока очищается от `<papi:...>` и `<placeholderapi:...>`, включая теги, которые становятся видны после разбора цветов. `<glyph:...>`, `<click:...>` и `<hover:...>` обрабатываются этим методом как обычный текст. Готовый компонент передавайте получателю или вставляйте в шаблон через `Placeholder.component`.
- Для работы со старым строковым форматом используйте `Color.Legacy.set(text)`. Например, `"&dТекст"` превращается в `"§dТекст"`, а `"&#ff6600"` — в `"§x§f§f§6§6§0§0"`. Завершающий код цвета сохраняется, даже если за ним пока нет текста. `Color.Legacy.clear(text)` удаляет это оформление. `Color.Legacy.setComponent(text)` возвращает компонент из такой строки, `Color.Legacy.serialize(component)` кодирует компонент для строкового API с поддержкой RGB. Эти методы читают угловые скобки в исходной legacy-строке буквально. Для пользовательского текста со смешанным оформлением предназначен `Color.playerComponent(text)`.
- `Color.stripPlayerPlaceholders(String)` удаляет обращения к PlaceholderAPI перед передачей текста внешнему форматтеру. Если тег становится виден только после разбора цветов, метод находит его в исходной строке и сохраняет запись цветов и текст вокруг. Если безопасно выделить такой фрагмент не удалось, результатом будет пустая строка.
- `Color.stripPlayerPlaceholders(String[])` очищает аргументы команды, включая тег, пересекающий несколько аргументов. Метод сохраняет число аргументов и их границы. Если очистка удалила весь ввод или безопасно выделить тег не удалось, он возвращает `null` для отмены команды.
- `Color.getPlayerColor(String)` принимает один цвет для аргумента команды, включая `a`, `&a`, `red`, `<red>` и RGB. Для неизвестного значения, градиента или начертания метод возвращает `null`.
- `Color.literal(String)` экранирует значение для вставки в текстовый узел. При нескольких подстановках передавайте их одним набором `TagResolver` в `component`.

Adventure-компоненты HLib используют API платформы, отдельная копия Adventure внутри HLib не поставляется. Компилируйте Bukkit-плагин против Adventure целевого сервера: полный `Velocity.jar` в classpath может незаметно заменить эти классы более новой версией и изменить JVM-сигнатуру вызова при неизменном Java-коде. В самой HLib для общего Bukkit/Velocity classpath используется BOM `{{dependency_version_adventure}}` и подготовленный Velocity без встроенного Kyori; это не основание автоматически повышать Adventure у всех потребителей. Правила разделения зависимостей описаны в [руководстве по сборке](Building-and-Troubleshooting#совместимость-adventure).

## Сообщения

`Informer` выбирает реализацию по текущей платформе.

### Paper/Bukkit

```java
Informer.send(player, Color.component("<green>Операция завершена"));
Informer.sendTitle(player, "<gold>Заголовок\n<white>Подзаголовок", 10, 60, 10);
Informer.sendActionBar(player, "<yellow>Подсказка");
Informer.broadcast("<aqua>Объявление");
```

Пять аргументов `sendTitle` означают `player`, `message`, `fadeIn`, `stay`, `fadeOut`. Время задаётся в тиках. Передача только части времён не поддерживается.

Строковые сообщения, title и action bar используют PlaceholderAPI только при его наличии. Без него текст остаётся без подстановки внешних placeholders. Переданный `Component` отправляется напрямую; PlaceholderAPI внутри него автоматически не вызывается.

### Velocity

```java
Informer.send(source, Color.component("<green>Операция завершена"));
Informer.sendTitle(player, "<gold>Заголовок\n<white>Подзаголовок", 10, 60, 10);
Informer.sendActionBar(player, "<yellow>Подсказка");
```

На Velocity `Informer.send` и `Informer.broadcast` передают строковый шаблон по `hlib:main` через текущее серверное соединение получателя. Backend читает `message` и шаблон через `readUTF`. Необязательное третье UTF-поле передаёт именованные компоненты, доверенные фрагменты MiniMessage и, при обращении к `<prefix>` или `<site_url>`, настройки отправившего прокси. Для него используйте `Color.Template.decode(text, bindings).componentFor(player)`. Имена ключей в `bindings` и `parsedBindings` передаются без угловых скобок и следуют правилам `@TagPattern` MiniMessage. Если подстановки формируются на прокси, `new Color.Template(text, Map.of("player", Component.text(name)))` сохраняет значение отдельно от разметки до разбора на backend.

Готовый `Component` отправляется напрямую. До подключения к серверу, при отказе транспорта или при размере пакета больше 32 766 байт HLib разбирает шаблон на прокси. Серверные теги PlaceholderAPI и Nexo доступны при разборе на Bukkit. Для доставки через канал необходим принимающий обработчик на каждом целевом сервере. Velocity регистрирует существующий канал `hlib:main`, чтобы получать события входящих пакетов. Первое UTF-поле задаёт тип пакета. Для типа `message` прокси блокирует пересылку от игрока на backend. Сам прокси отправляет сообщения через текущее серверное соединение игрока. Доступ к backend должен проходить через доверенный прокси.

### Boss bar

```java
org.bukkit.boss.BossBar bar = Informer.BossBar.createBukkit(
	"<green>Загрузка",
	Informer.BossBar.Color.GREEN,
	Informer.BossBar.Style.SOLID,
	0.5D
);
```

Progress должен находиться в диапазоне `0.0–1.0`.

### HTTP helper

`Informer.url(...)` и `Informer.head(...)` выполняют синхронный сетевой запрос. Не вызывайте их в main thread сервера. При ошибке методы возвращают пустую строку или `null` и печатают stack trace; статус ответа отдельным объектом не предоставляется.

Поддерживаются GET, POST, JSON POST и HEAD; timeout указывается в секундах, по умолчанию — `3`. `url` возвращает тело ответа, в том числе тело HTTP-ошибки; `head` при статусе от `400` возвращает `null`.

```java
Scheduler.doAsync(() -> {
	String response = Informer.url(
		"https://example.com/api/status",
		Map.of("X-Client", "example-plugin")
	);
	Informer.send(Component.text(response));
});
```

Дополнительные overload принимают `Map<String, String>` с заголовками. Они переопределяют заголовки для того же URL из `info.yml`; точное устройство настройки описано в [конфигурациях](Configuration).

## Планировщик

Общий facade `Scheduler` предоставляет async-задачи. Delay и period задаются в Minecraft-тиках; на Velocity один тик преобразуется в 50 миллисекунд.

Начиная с HLib 7.2, `Scheduler.Velocity.doAsyncLaterWithId`, `doAsyncRepeatWithId` и `stop` используют общую блокировку при выделении ID, регистрации и отмене задачи. ID сохраняется локально до вызова планировщика: параллельные и вложенные вызовы не перепривязывают возвращённый ID к чужому `ScheduledTask`. Тело `Runnable` по-прежнему выполняется планировщиком Velocity.

```java
Scheduler.doAsyncLater(() -> Informer.send("Прошла одна секунда"), 20L);

int taskId = Scheduler.doAsyncRepeatWithId(
	() -> Informer.send("Периодическая задача"),
	0L,
	20L
);

Scheduler.stop(taskId);
```

Для Bukkit доступны sync-методы:

```java
Scheduler.Bukkit.doSync(() -> player.teleport(location));
Scheduler.Bukkit.doSyncLater(() -> Informer.send(player, "Готово"), 20L);
```

Правила потоков:

- Bukkit API, мир, сущности и инвентари меняйте в main thread.
- SQL, HTTP и файловые операции выполняйте вне main thread.
- Общего `Scheduler.doSync` для Velocity нет.
- Завершившиеся id автоматически не удаляются из внутреннего реестра; отменяйте долгоживущие задачи явно.

## Cooldown

`Cooldowner` хранит время окончания в памяти. Некоторые встроенные типы помечены как strict и дополнительно требуют MySQL; `COMMAND` работает без базы.

```java
String key = Cooldowner.key("example", player.getUniqueId().toString());

if (Cooldowner.inCooldown(key, Cooldowner.Type.COMMAND)) {
	long seconds = Cooldowner.getTimeLeft(key, Cooldowner.Type.COMMAND);
	Informer.send(player, Color.component("<red>Подождите " + seconds + " сек."));
	return;
}

Cooldowner.start(key, Cooldowner.Type.COMMAND, 10L);
```

Типы cooldown зафиксированы в enum и расширить их без изменения HLib нельзя. Всегда добавляйте namespace своего плагина в ключ, чтобы избежать коллизий. Завершение сессии должно удалять принадлежащие ей ключи через `remove`.

Перегрузки `start` и `getTimeLeft` принимают `TimeUnit`, в том числе `MILLISECONDS`. Перевод остатка в секунды округляется вниз: для проверки короткой задержки используйте `inCooldown` или остаток в миллисекундах. `remove(name, type)` очищает только указанный ключ и тип. Для локальных типов с `strict == false` эти операции не обращаются к БД.

Хранилище потокобезопасно, но последовательность `inCooldown` → `start` не является одной атомарной операцией. Если один ключ используется несколькими потоками, защищайте такую последовательность общей блокировкой вызывающего кода.

Для strict-типов сначала зарегистрируйте пул через `Tools.setMysqlInstance(...)` и вызовите `Cooldowner.initMySQL()`. Инициализация асинхронна; её готовность отдельным callback не сообщается. Обычный `COMMAND` этого не требует.

## Предметы

`ItemBuilder.create(Material)` создаёт шаблон предмета из выбранного Bukkit-материала. Вариант `ItemBuilder.create()` начинает с `Material.STONE`. Задайте свойства цепочкой вызовов и завершите её методом `build(player)`, чтобы получить `ItemStack` с персональными подстановками в имени и описании. Для предмета без привязки к игроку используйте `build()`.

```java
ItemBuilder diamond = ItemBuilder.create(Material.DIAMOND)
		.setName("<aqua>Редкий алмаз")
		.setLore(List.of("<gray>Владелец: <papi:player_name>"))
		.setGlowing(true)
		.addNBT("example-item", true);
ItemStack item = diamond.build(player);
ItemStack bundle = ItemBuilder.create(diamond).setAmount(8).build(player);
```

`ItemBuilder.create(diamond)` копирует настройки шаблона. В примере копия даёт стопку из восьми алмазов, а исходный шаблон по-прежнему собирает по одному. С версии 7.14 публичными точками создания служат три фабрики `create`. Перед установкой этой версии переведите плагины с прямыми вызовами конструкторов на фабрики и пересоберите их.

Доступные операции:

- Bukkit `Material` или строковый material id.
- Имя, lore, количество и unsafe enchantments.
- Unbreakable, glow и item flags.
- Pattern для banner и shield.
- Custom model data и item model для Paper 1.21.11+. Числовой `setCustomModelData(Integer)` хранится в первом float современного `CustomModelDataComponent`; формат пользовательского API сохранён.
- Строковые и boolean NBT-значения внутри compound `hlib`.
- Разрешение namespace-предметов ItemsAdder и Nexo при наличии соответствующего плагина.

NBT API версии `{{dependency_version_itemnbt}}` включён в HLib. PlaceholderAPI для сборки обычного предмета не обязателен; он используется только для подстановок в material, имени и lore, если установлен.

Не переиспользуйте один builder после смены material между potion, armor, banner и shield: внутренние type-флаги не сбрасываются. Не передавайте `null` в `setAmount`.

Для optional custom item предусмотрен `setMaterial("namespace:id", player, Material.EMERALD)`: если идентификатор не разрешился в ItemsAdder/Nexo или Bukkit Material, либо строка пуста, используется указанный fallback. Это относится и к Nexo ID без namespace. `null` fallback означает `STONE`; overload без явного fallback также использует `STONE`. Обычные Bukkit material names дополнительно валидируйте при чтении настройки.

`hideItemFlags(true)` скрывает все доступные `ItemFlag`, включая атрибуты. В [инвентарном меню](Menus) можно передать builder прямо в `item` или `button`. Меню собирает предмет для своего игрока и обрабатывает действия со слотами. Правила использования предметов в игровом мире задаёт вызывающий плагин.

## Время и числа

### Длительность

```java
String text = DateTimeFormatter.format(3_661L);
Long millis = DateTimeFormatter.getMillisFromCustomString("15m");
```

Поддерживаются суффиксы `s`, `m`, `h`, `d`, `w`, `y`. Месяц в форматтере считается как 30 дней, год — 365 дней. Форматирование ориентировано на русские строки из `info.yml`.

### Короткие числа

```java
String value = ShortNumbersFormatter.format(1_250_000L);
```

Суффиксы настраиваются в `short-numbers-suffixes` файла `info.yml` из data directory HLib. На Paper/Bukkit типичный путь — `plugins/HLib/info.yml`. Деление целочисленное: дробная часть отбрасывается.

### Безопасный parsing

`Tools.parseInt`, `parseLong`, `parseDouble` и похожие методы возвращают `0` при любой ошибке. Используйте их только там, где нулевое значение допустимо; для валидации пользовательского ввода лучше применить обычный parser с обработкой исключения.

`data.CompiledPattern.DASHED_IDENTIFIER_32.matches(value)` проверяет полное совпадение идентификатора из 1–32 символов: строчные ASCII-буквы `a–z`, цифры `0–9` и дефис `-`.

### Общие регулярные выражения

`data.CompiledPattern` хранит один заранее скомпилированный `Pattern` на константу. Новые фиксированные выражения добавляйте в этот каталог, а подходящие существующие используйте напрямую: локальные поля `Pattern` и повторная компиляция того же литерала не нужны. Динамические выражения из настроек остаются динамическими. `matches` проверяет всю строку, `find` ищет первое совпадение, `matcher` создаёт отдельный `Matcher` для вызова; сам `Matcher` нельзя разделять между потоками.

`LEGACY_TEXT_FORMAT_TOKEN` находит один элемент исходного оформления. Это короткий код (`&d`, `§d`), RGB (`&#RRGGBB`, `§#RRGGBB`, `{#RRGGBB}`, `&x&f&f&0&0&0&0`) или целый градиент. Именованная группа `gradient` заполнена только для градиента. В записи Mojang требуется шесть пар «маркер + hex-цифра». Маркеры `&` и `§` можно смешивать.

`SECTION_SIGN_FORMAT_CODE` находит управляющий код в строке с маркером `§`. Составной RGB распознаётся целиком. Группа `styleReset` выделяет цвет, RGB или `§r`, которые сбрасывают прежние начертания. При очистке строки удаляется и одиночный маркер `§x`.

```java
boolean valid = CompiledPattern.CONFIG_IDENTIFIER.matches("winter_shop");
Matcher matcher = CompiledPattern.CART_PLACEHOLDER.matcher("give <player> diamond");
```

Импорты примера: `net.dehasher.hlib.data.CompiledPattern` и `java.util.regex.Matcher`.

| Константа | Контракт |
| --- | --- |
| `CART_PLACEHOLDER` | Тег с именем из строчных ASCII-букв, цифр и подчёркиваний, при необходимости с числовым индексом после двоеточия. Группа 1 содержит аргумент без скобок |
| `COMMAND_ARGUMENT` | Один или более символов: Unicode-буквы и числа, `_:.+/@%&=,-`; пробелы и скобки запрещены. Это проверка аргумента команды, не shell escaping и не замена `FAWE_COMMAND_CHARACTERS` |
| `AI_HTML_TAG` | Только `b`, `strong`, `i`, `em`, `s`, `del`, `u`, `code`, `kbd`, `br`; ASCII case-insensitive через `(?i)`. Группы 1/2/3: закрывающий `/`, имя тега, завершающий `/`; разрешён пробел перед последним `/` или `>` |
| `HTML_ENTITY` | Числовая десятичная, числовая HEX или именованная entity с `&` и `;`; синтаксический поиск без проверки существования имени и декодирования |
| `BLOCK_SEGMENT_AMOUNT` | `segment_amount=` и одна или более ASCII-цифр; `group(1)` содержит число. Поддерживает чтение и `matcher(...).replaceFirst(...)` |
| `CONFIG_IDENTIFIER` | 1–64 символа: строчные ASCII-буквы, цифры, `_` и `-`; отличается от `DASHED_IDENTIFIER_32` длиной и разрешённым подчёркиванием |
| `HEX_64_LOWERCASE` | Ровно 64 ASCII HEX-символа `0–9a–f`, только нижний регистр |
| `HEX_64` | Ровно 64 ASCII HEX-символа `0–9a–fA–F`, оба регистра |
| `NAMESPACED_KEY` | Непустые namespace и path через `:`; namespace допускает `a–z0–9._-`, path дополнительно `/` |

Разные ограничения не объединяются ради похожего текста: `HEX_64` не заменяет `HEX_64_LOWERCASE`, `CONFIG_IDENTIFIER` не расширяет `DASHED_IDENTIFIER_32`. Для имени игрока используется существующий `PLAYER_NAME` с 3–16 ASCII-буквами, цифрами или `_`. Обращайтесь к константам по имени. При переходе на 8.5 обновите обращения к переименованным полям и пересоберите потребителя; порядковый номер элемента зависит от версии каталога.

## Геолокация IP

`Tools.getGeo(String)` и `Tools.getGeo(InetAddress)` возвращают `data.Geo` либо `null`, когда база ещё недоступна, адрес неверен или в базе нет записи. Строковый overload принимает только IPv4/IPv6 и не выполняет DNS-запросы. `Geo` — record с компонентами `countryCode`, `country`, `region`, `city`, `latitude`, `longitude`. Названия локализованы согласно `Info.GeoIP.locale` с fallback на английский; отсутствующие названия — пустые строки, координаты могут быть `null`. IP-геолокация приблизительна.

HLib сам открывает сохранённый `GeoLite2-City.mmdb` при загрузке и асинхронно скачивает свежую копию при каждом запуске. Lookup читает общий потокобезопасный reader в памяти и не обращается к сети. Загружаемый файл ограничен 256 MiB и проверяется как GeoLite2-City до замены; при неудаче сохраняется прежняя рабочая база. На первом запуске до завершения скачивания API может вернуть `null`. При выключении HLib загрузка отменяется и reader закрывается.

Перед скачиванием HLib удаляет оставшиеся от предыдущих запусков обычные файлы `.GeoLite2-<число>.mmdb` в каталоге плагина; основная база, символические ссылки, каталоги и файлы с другими именами не затрагиваются. При выключении после отмены загрузки и закрытия HTTP-соединения HLib ожидает завершения задачи до 45 секунд, чтобы она успела удалить текущий временный файл. Прерывание ожидающего потока не отменяет очистку; флаг прерывания восстанавливается после ожидания. Если процесс завершён аварийно, оставшиеся временные файлы очищаются при следующем запуске.

По умолчанию используется существующий источник проекта `{{url_site}}/libs/files/GeoLite2-City.mmdb`; HLib не требует license key и не гарантирует свежесть самого внешнего источника. Официальные загрузки MaxMind требуют аккаунт и ключ: [GeoLite documentation](https://dev.maxmind.com/geoip/geolite2-free-geolocation-data/). HLib не обходит требования официального сервиса и не содержит чужих учётных данных.

## Мир, игроки и опыт

Следующие операции используют Bukkit/Paper API:

| Класс | Назначение |
|---|---|
| `Locationer` | центр блока, направления, 2D-дистанция и повороты `BlockFace` |
| `Experience` | total experience и расчёт опыта уровня |
| `Vector3D` | конструкторы из `Location` и `Vector`; арифметические операции возвращают новый вектор |
| `Tools` | ближайшие блоки/игроки/сущности, damager, target player, UUID и skin data |

Проверяйте `null`, совпадение миров и правильный поток. `Tools.getNearbyBlocks` возвращает куб, а не сферу.

## Переводы Minecraft

`Translator` асинхронно скачивает vanilla locale-файлы и устанавливает Adventure `TranslationRegistry`.

```java
Translator.init();
String materialName = Translator.getMaterialName(Material.DIAMOND, player);
```

Кроме `getMaterialName(...)`, доступны `getBlockName(...)`, `getName(...)` для translation key и overload с явным `Locale`. По умолчанию используется `Locale.US`, для игрока — его locale.

Готовность не возвращается через `Future` или callback. До завершения загрузки метод может вернуть translation key. Инициализация запрашивает manifest по адресу `{{url_repos}}/minecraft/version_manifest.json`; наличие файлов в `plugins/HLib/lang` не отменяет этот сетевой запрос. Используйте перевод Minecraft только на Bukkit/Paper.

## Базовые классы команд

`HCommandBukkit`, `HCommandVelocity` и `HCommandAnimatedBukkit` не являются универсальным command framework:

- Создание объекта не регистрирует команду в платформе.
- Право строится как `<имя класса плагина без Loader>.command.<имя команды>` в нижнем регистре и должно существовать в фиксированном enum `Permission`, иначе выполнение завершится `IllegalArgumentException`.
- Bukkit-конструктор изменяет список aliases, поэтому `List.of(...)` использовать нельзя.
- Lifetime-limit автоматически не сбрасывается.
- На Velocity базовый `execute(invocation)` после проверки права, cooldown и лимита вызывает `run(invocation)`. Переопределяя `execute`, передайте управление через тот же метод: он очищает аргументы игрока от обращений к PlaceholderAPI и прекращает выполнение при отказе. Консоль передаёт исходные аргументы.
- Сообщения об отсутствии права, cooldown и лимите из `StorageController` по умолчанию пустые. Их задаёт использующий библиотеку плагин через `setNoPermMessage`, `setCommandCooldownMessage` и `setCommandLimitMessage`; для времени cooldown используется `<time>`.

Для команд с произвольными permission nodes используйте штатный command API Paper или Velocity. Базовые классы HLib подходят проектам, чьи права уже представлены в `Permission`.

`HCommandBukkit.execute(...)` возвращает фактический результат `run(...)`: `false` сохраняет отказ команды, `true` означает принятую командой операцию. Счётчик использования и cooldown обновляются только при `true`. Прежняя реализация всегда возвращала `true` после `run` и скрывала отказ обработчика. Это не подтверждает завершение внутренней асинхронной задачи стороннего плагина. Штатный Bukkit `dispatchCommand` также не сохраняет результат `Command.execute`; для его проверки вызывающая сторона на основном потоке разрешает зарегистрированный `Command`, проверяет доступность владельца и вызывает `execute` напрямую.

### Предварительная проверка команд

`net.dehasher.hlib.command.HCommandPreflight` и `HCommandBukkit.canExecute(sender, alias, arguments)` добавлены в HLib `6.24`. Базовый `canExecute` возвращает `true`; подкласс команды переопределяет его для проверки доменных условий без запуска команды, оплаты или изменения игрового состояния. При отказе реализация может сообщить причину нужному адресату и вернуть `false`. `HCommandPreflight` не отправляет сообщения и не выполняет команды.

Потребитель на основном потоке вызывает `HCommandPreflight.prepare(sender, commands)`. Пробелы по краям и один начальный `/` убираются; label приводится к нижнему регистру, а аргументы делятся по одиночному пробелу с сохранением пустых аргументов между пробелами, как при Bukkit dispatch. Для каждой строки сохраняются объект реально зарегистрированной команды, label и неизменяемый список аргументов. Внешние изменения исходного списка команд не меняют подготовленную проверку.

`Prepared.check()` также требует основной поток и возвращает `ALLOWED`, `DENIED` или `UNAVAILABLE`. Пустой список команд, неизвестная или пустая команда, замена объекта команды и отключённый владелец `PluginIdentifiableCommand` дают `UNAVAILABLE`. Для команд типа `HCommandBukkit` вызывается `canExecute`; первый `false` даёт `DENIED`. Каждый вызов получает отдельный массив аргументов, поэтому реализация не меняет аргументы повторной проверки. Если отказов нет, результат — `ALLOWED`. Исключения `canExecute` передаются вызывающему коду без подавления.

Проверяйте результат до списания и снова на основном потоке после подтверждённой асинхронной оплаты, непосредственно перед первым внешним действием. При отказе до первой попытки команды потребитель может выполнить одну компенсацию; сообщения об общей недоступности и обработку ошибок также определяет потребитель. `HCommandPreflight` не резервирует призы или ресурсы, не проводит оплату и не делает список произвольных команд атомарной транзакцией. Для других Bukkit-команд `ALLOWED` означает только неизменность регистрации и включённость владельца, если он доступен через `PluginIdentifiableCommand`. Доменную проверку предоставляет сама команда через `canExecute`; обычные проверки прав, cooldown и лимита внутри `HCommandBukkit.execute` остаются на этапе выполнения и отдельно не запускаются.

## Другие специализированные классы

| Класс | Когда использовать |
|---|---|
| `Reflections` | загрузка собственного versioned NMS bridge |
| `Requestor` | временные запросы; корректно используйте только `TimeUnit.SECONDS` |
| `Performance` | локальные метрики и обмен через Redis; CPU/TPS/MSPT через Spark |
| `data.HPlayer` | собственный числовой ID и имя игрока в SQL; требуется явная инициализация |
| `StringRepairer` | удаление bidi и RTL-диапазонов; не для multilingual chat |
| `Console` | упрощённый Bukkit sender с безусловными правами, не полная консоль |

Подробные ограничения этих классов приведены в [каталоге API](API-Reference) и разделе [решения проблем](Building-and-Troubleshooting).

`Performance.init()`, периодические вызовы `Performance.update()`, `Translator.init()` и инициализацию SQL-моделей запускает использующий библиотеку плагин. HLib не включает эти подсистемы автоматически.

## Минимальная версия и NMS

Bukkit/Paper-путь рассчитан на Paper 1.21.11 и Java 25. `Tools.requireBukkitVersion` сравнивает полную версию с patch-компонентом, enum `BukkitVersion` содержит поколения `V1_21` и `V26`. PacketEventsHook использует современный протокол через нативные типы PacketEvents; прежнего исключения для ProtocolLibHook больше нет. Это версия серверного API, а не обещание совместимости каждого клиентского протокола.

`NMS.VERSION` определяется поиском версионного `CraftWorld`; при отсутствии подходящего класса возвращается `UNKNOWN`. На Paper 1.21.11 штатный classloader преобразует reflection-имя `v1_21_R7.CraftWorld` в актуальный класс без версии в пакете. `Reflections` сохраняет загрузку самостоятельных версионных адаптеров. Константы эффектов, частиц, зачарований и типов сущностей, а также обёртка `NMS.Inventory` удалены: потребители вызывают `PotionEffectType`, `Particle`, `Enchantment`, `EntityType` и `InventoryView` напрямую. Например, `ItemsController.toggleGlowing` использует `Enchantment.LUCK_OF_THE_SEA`, а чтение предмета по raw slot выполняется через `view.getItem(slot)` с прежними параметрами. `NMS.getSound` и `NMS.Packets` сохранены. `AttributeController` возвращает типизированные `Attribute` и `AttributeInstance` из Registry.

`Tools.headModify` устанавливает текстуру через Paper `PlayerProfile` и `SkullMeta`; `createProfileExact` сохраняет переданные UUID и имя даже при совпадении UUID с онлайн-игроком; при null/пустом имени профиль создаётся без имени с заданным или случайным UUID; старый `UnsafeValues.modifyItemStack` и legacy NBT удалены. `Tools.getDamager` получает владельца любого `Projectile`, включая `Firework`, через `getShooter()`: вызывающий код задаёт его через `setShooter()`. Metadata `arrow-firework-shooter` больше не читается. `Performance.gc()` удалён: на поддерживаемых версиях он ничего не выполнял.

Строковые API сообщений и title сохранены; миграция не переводит их в компоненты. `Translator` использует `translationKey()` и актуальный `TranslationStore`; существующие Adventure-компоненты продолжают обрабатываться как компоненты. `Console` реализует обязательный Paper-метод `name()`, сохраняя строковый `getName()`.

`Translator` сохраняет поддержку пользовательских объектов с публичным `getTranslationKey()`; для Paper/Adventure `Translatable` используется типизированный `translationKey()`. `AttributeController` возвращает null для неизвестного или некорректного имени атрибута, пустой Optional для недоступного экземпляра/значения и false, если установка base value отклонена. Переход на типизированный API сохраняет прежний способ обработки таких ошибок.