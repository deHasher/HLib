# Интеграции

Hook-классы HLib - тонкие адаптеры над API сторонних плагинов. Они не устанавливают зависимости, обычно не проверяют их наличие и могут не загрузиться без соответствующего API.

## Безопасный шаблон

Проверяйте доступность необязательного плагина после загрузки зависимостей. В этом примере игрок получает предупреждение, если WorldGuard запрещает строительство в указанной точке.

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.data.Plugin;
import net.dehasher.hlib.hook.WorldGuardHook;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class BuildWarnings {
	public static void warnIfDenied(Player player, Location location) {
		if (!Bukkit.getPluginManager().isPluginEnabled(Plugin.WORLD_GUARD.getName())) return;
		if (!WorldGuardHook.canBuild(player, location)) {
			Informer.send(player, "<red>Здесь нельзя строить");
		}
	}
}
```

`Plugin.isEnabled()` кэширует первый результат навсегда. На Bukkit он проверяет наличие плагина в менеджере, а не его текущее состояние `isEnabled()`. Не вызывайте его из static initializer или до завершения загрузки зависимостей; при необходимости дополнительно проверьте `Bukkit.getPluginManager().isPluginEnabled(...)`. Hot reload сторонних плагинов этот кэш не учитывает.

Если исходный код импортирует типы стороннего API, добавьте это API как `compileOnly` и в свой build. HLib не экспортирует compile-only JAR автоматически.

HLib сохраняет PacketEvents необязательным в своём `paper-plugin.yml`. Вызовы PacketEvents выполняются без проверок наличия плагина. В enum `Plugin` доступны одновременно `PACKET_EVENTS` и `PROTOCOL_LIB`; наличие последней константы не возвращает ProtocolLibHook, wrappers или зависимость ProtocolLib в HLib.

## Каталог hook-классов

| Hook                 | Требуемый плагин/API                          | Основные возможности                                      | Важное ограничение                                                                   |
|----------------------|-----------------------------------------------|-----------------------------------------------------------|--------------------------------------------------------------------------------------|
| `BotSentryHook`      | BotSentry                                     | async добавление IP в whitelist                           | IP не валидируется, completion не возвращается                                       |
| `ChunkyBorderHook`   | ChunkyBorder                                  | border center и size                                      | синхронно читает `borders.json`; rectangular border не поддержан                     |
| `CMIHook`            | CMI и CMILib                                  | user, vanish, god, speed, jail, metadata                  | большинство изменений не переключает поток автоматически                             |
| `EmoteCraftHook`     | Emotecraft для Paper из `libs/emotecraft.jar` | Поиск, запуск, остановка и загрузка эмоций                | `reload(plugin)` синхронно читает ресурсы переданного плагина                        |
| `LibsDisguisesHook`  | LibsDisguises                                 | состояние и снятие disguise                               | сначала проверяйте `isDisguised`                                                     |
| `LuckPermsHook`      | LuckPerms                                     | permissions, expiry, prefix/suffix, groups                | sync lookup блокирует; setPrefix/setSuffix удаляет все старые meta nodes             |
| `NexoHook`           | Nexo                                          | custom item, model, permission и item config              | config перечитывается с диска; Paper manifest HLib не объявляет Nexo                 |
| `PlaceholderAPIHook` | PlaceholderAPI, опционально                   | замена placeholders в строке или списке                   | без плагина возвращает вход без изменений                                            |
| `PlasmoVoiceHook`    | Plasmo Voice, опционально                     | проверка голосового соединения, permission-константа      | принимает уже инициализированный серверный API; не проверяет громкость и mute        |
| `PacketEventsHook`   | PacketEvents                                  | listeners с владельцем, fake armor stand, нативные пакеты | low-level и version-sensitive; см. [Пакеты](Packets)                                 |
| `SparkHook`          | spark                                         | CPU, TPS и MSPT                                           | TPS и MSPT доступны только на Bukkit. Значение `-1` означает, что метрика недоступна |
| `TABHook`            | TAB; для reset также LuckPerms                | tab/tag prefix и suffix                                   | изменения планируются sync; `null` reset требует LuckPerms                           |
| `UltimateTimberHook` | UltimateTimber                                | проверка falling block animation                          | только Bukkit entity state                                                           |
| `VaultHook`          | Vault и economy provider                      | доступ к `Economy`                                        | provider захватывается один раз при загрузке класса                                  |
| `WorldEditHook`      | WorldEdit/FAWE                                | selection и vertical expand                               | `expandVert` подавляет ошибки                                                        |
| `WorldGuardHook`     | WorldGuard                                    | regions, flags, build, owner/member, bypass               | часть методов не проверяет отсутствующий RegionManager                               |

## Версии API в сборке

Значения берутся из `gradle.properties`. Это версии compile-only API, а не гарантия совместимости со всеми версиями Minecraft или самого плагина.

| API            | Версия                                  |
|----------------|-----------------------------------------|
| PlaceholderAPI | `{{dependency_version_placeholderapi}}` |
| Plasmo Voice   | `{{dependency_version_plasmovoice}}`    |
| Vault          | `{{dependency_version_vault}}`          |
| LuckPerms      | `{{dependency_version_luckperms}}`      |
| WorldEdit      | `{{dependency_version_worldedit}}`      |
| WorldGuard     | `{{dependency_version_worldguard}}`     |
| LibsDisguises  | `{{dependency_version_libsdisguises}}`  |
| PacketEvents   | `{{dependency_version_packetevents}}`   |
| spark          | `{{dependency_version_spark}}`          |

Часть API подключена из локальных JAR в `libs`; у таких зависимостей нет отдельного параметра версии в `gradle.properties`.

## Emotecraft

`EmoteCraftHook` работает с Paper-форком Emotecraft из `libs/emotecraft.jar`. Плагин устанавливается на сервер отдельно. В `getEmote(String)` и перегрузках `playEmote` используется `com.zigythebird.playeranimcore.animation.Animation`. Потребителям, работавшим с `KeyframeAnimation`, нужно обновить тип и пересобрать код.

- `EmoteCraftHook.reload(plugin)` проверяет ресурсы `emotes/<ИМЯ>.json` для `PISS`, `KISS`, `CRY`, `VOMIT`, `RF` и `RV` в JAR переданного плагина. Файл в каталоге из настроек Emotecraft заменяется только после успешного чтения ресурса загрузчиком Emotecraft. Если ресурс отсутствует или не содержит читаемой анимации, прежний файл сохраняется.
- `EmoteCraftHook.reload()` перечитывает каталог без копирования ресурсов. Оба варианта синхронно обновляют реестр и сообщают клиентам об удалённых публичных эмоциях. Выполняйте перезагрузку при обновлении ресурсов.
- `EmoteCraftHook.getEmote("KISS")` ищет по имени в текущем реестре публичных и скрытых анимаций без учёта регистра. При отсутствии эмоции или выключенном плагине результат равен `null`.
- `EmoteCraftHook.playEmote(player, EmoteCraftHook.Emotes.KISS)` принудительно запускает эмоцию. Передайте `false` третьим аргументом, чтобы игрок мог остановить её сам. Неизвестная эмоция не прерывает текущую. Для явной остановки вызовите `EmoteCraftHook.stopEmote(player)`.
- `EmoteCraftHook.isEmotePlayed(player)` проверяет состояние на сервере. `EmoteCraftHook.isEmotecraftPlayer(player)` проверяет подписку подключённого игрока на канал `emotecraft:emote`.

## Plasmo Voice

Чтобы проверить подключение игрока к голосовому серверу, вызовите `PlasmoVoiceHook.hasVoiceChat(voiceServer, player)`. Передайте экземпляр `PlasmoVoiceServer`, полученный аддоном через штатную инъекцию Plasmo Voice, и Bukkit-игрока `Player`. Hook не создаёт и не регистрирует аддон, не запускает сервер и не обращается к приватным полям стороннего плагина.

При null в любом аргументе, offline-игроке или отсутствии голосового игрока возвращается false. Иначе метод находит игрока по исходному UUID и возвращает `VoicePlayer.hasVoiceChat()` без кэширования. В API {{dependency_version_plasmovoice}} это наличие UDP-соединения: установленного мода без подключения недостаточно. Выключенный звук, громкость и mute микрофона метод не проверяет. Вызов синхронный и сам не переключает поток; из Bukkit-обработчиков вызывайте его в основном потоке.

`SPEAK_PERMISSION` сохраняет значение `pv.activation.*`. Загрузка hook-класса и чтение этой константы не требуют классов Plasmo Voice; типизированный метод предназначен для работы с установленным серверным API. Зависимость `su.plo.voice.api:server` подключена как compileOnly, внутрь JAR не включается. Paper descriptor объявляет PlasmoVoice необязательным, с load BEFORE и join-classpath true.

Семантика подтверждается [контрактом VoicePlayer](https://github.com/plasmoapp/plasmo-voice/blob/2.1.10/api/server-proxy-common/src/main/java/su/plo/voice/api/server/player/VoicePlayer.java) и [реализацией серверного игрока](https://github.com/plasmoapp/plasmo-voice/blob/2.1.10/server/common/src/main/java/su/plo/voice/server/player/VoiceServerPlayerEntity.java).

## Telegram

HLib предоставляет `net.dehasher.hlib.client.TelegramClient` с конструктором `TelegramClient(String token)`, методом `JsonObject execute(String method, JsonObject payload) throws IOException` и `close()`. Метод синхронно отправляет JSON POST к официальному Bot API и возвращает полный envelope, включая `ok: false`, `error_code` и `parameters.retry_after`.

`TelegramClient` и `net.dehasher.hlib.client.VKClient` используют [Apache HttpClient 5](https://hc.apache.org/httpcomponents-client-5.6.x/migration-guide/migration-to-classic.html) версии {{dependency_version_httpclient}}. Клиенты обрабатывают ответ внутри callback и отменяют запрос по истечении срока или при закрытии. Для VK сохранены проверка HTTP 200 и предел ответа 2 MiB. В режиме SOCKS соединение с прокси и передача имени назначения происходят до штатного TLS-рукопожатия HttpClient. При обновлении HttpClient проверяйте `setDetachedSocketFactory`, отмеченный в версии 5.7 как внутренний API.

Один клиент допускает до четырёх параллельных запросов, поэтому long polling не блокирует отправку уведомления. Лимиты: соединение и ожидание connection pool - 10 секунд, чтение - 30 секунд, весь запрос - 45 секунд, ответ - 4 MiB. Автоматические повторы, redirects и cookies выключены. HTTP CONNECT поддерживает scoped proxy credentials без JVM-флагов, SOCKS4a/SOCKS5 передают имя конечного хоста прокси. TLS использует стандартную проверку сертификата и hostname. Глобальные proxy properties и `Authenticator` не меняются.

Токен не записывается в `info.yml`. Сообщения исключений transport не включают URL, токен, credentials, содержимое запроса или вложенные сетевые исключения. `close()` отменяет активные запросы и закрывает пул; повторный `close()` безопасен, новые запросы после закрытия отклоняются. Настройки прокси описаны в [конфигурации HLib](Configuration#собственный-infoyml-hlib).

## PlaceholderAPI

Чтобы показать игроку его имя, вызовите `Informer.send(player, Color.componentFor(player, "<green>Игрок: <papi:player_name>"))`.

Шаблоны используют `<papi:идентификатор>`. Идентификатор может содержать точки, например `<papi:example.group_name>`. Неизвестный тег сохраняется в тексте. В одном разборе шаблона каждое имя запрашивается у расширения один раз. Расширение возвращает значение по стандартному внешнему контракту PlaceholderAPI. HLib разбирает отображаемое значение тем же способом, что и оформляемый игроком текст. Например, ответ `&x&f&f&f&6&0&0110 млн&f¤` показывает «110 млн» цветом `#fff600` и белый знак валюты. Также поддерживаются `&d`, `§d`, `&#RRGGBB`, `{#RRGGBB}`, градиенты `{#FFFFFF>}текст{#FF0000<}` и косметические теги MiniMessage. Текст без собственного цвета наследует цвет шаблона. Вложенное обращение к PAPI удаляется из значения. Теги клика и наведения в значении остаются буквальным текстом. Для строкового результата собственного расширения доступен `PlaceholderAPIHook.output(component)`. Если расширение показывает отсутствие значения красным дефисом, `PlaceholderAPIHook.none()` возвращает дефис со сбросом цвета для следующего фрагмента строки.

`PlaceholderAPIHook.setPlaceholders(player, input)` делает один проход для машинных строк, например идентификатора материала. Для команды `renderCommand(player, command)` проверяет подстановки в аргументах, запрещает динамический первый токен и возвращает `null`, если значение выходит за допустимые символы аргумента. Если код заменяет локальные параметры до вызова, передайте оба варианта в `renderCommand(player, template, command)` для сравнения исходного и итогового адресата. У `cmi titlemsg <цель> <текст>` отдельно преобразуется показываемый текст, включая переносы строк. Если цель содержит подстановку, её итоговое значение должно быть именем игрока из 3–16 латинских букв, цифр или подчёркиваний. Динамическая цель `all` отклоняется. Теги глифов и сдвигов из шаблона сохраняются для обработки Nexo после отправки CMI, в том числе внутри градиента. Цвета из результата PlaceholderAPI допускаются. В подстановках для текста заголовка разрешён дефис ASCII U+002D (`-`). Длинное тире U+2014 в результате подстановки приводит к отклонению заголовка. Если результат содержит управляющий синтаксис внешней команды или другой неподдерживаемый символ, заголовок отклоняется целиком. Команду с результатом `null` пропускают.

Расширения placeholders устанавливаются отдельно. Для корректного порядка загрузки объявляйте используемую интеграцию в descriptor своего плагина; на Paper также обеспечьте доступ к её classpath.

## LuckPerms

Вызовите `grantIfAllowed` из основного потока Bukkit. LuckPerms асинхронно проверит право `example.feature`. Обработчик `grantFeature` выполнится в основном потоке, если у игрока есть право и он всё ещё в сети.

```java
import net.dehasher.hlib.Scheduler;
import net.dehasher.hlib.hook.LuckPermsHook;
import org.bukkit.entity.Player;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class FeatureAccess {
	public static CompletableFuture<Void> grantIfAllowed(Player player, Consumer<Player> grantFeature) {
		return LuckPermsHook.hasPermissionAsync(player.getUniqueId(), "example.feature")
				.thenAcceptAsync(allowed -> {
					if (allowed && player.isOnline()) grantFeature.accept(player);
				}, Scheduler.Bukkit::doSync);
	}
}
```

Типизированные overload `addPermission`, `addPermissionExpiry`, `removePermission`, `hasPermission` и `hasPermissionAsync` принимают `PermissionNode` из любого локального каталога. Hook использует его `getValue()`; `isAdminSkip()` относится к `Tools.isPerm` и не подменяет решение LuckPerms. Строковые overload проверок сохранены.

Методы `hasPermission(String, ...)` и `hasPermissionAsync(String, ...)` строят offline UUID по имени. Если доступен UUID учётной записи в online-mode, передавайте его напрямую.

Для нескольких проверок офлайн-игрока вызывайте `LuckPermsHook.permissions(name)` в фоновом потоке. Метод ищет UUID через `lookupUniqueId`. Если запрос успешно вернул `null`, UUID вычисляется через `Tools.offlineUUID(name)`, поэтому передавайте имя с точным регистром. Затем `loadUser` загружает пользователя. Общее время ожидания двух запросов ограничено пятью секундами. Таймаут, ошибка выполнения или прерывание приводят к `IllegalStateException`. При прерывании флаг потока восстанавливается. При ошибке нельзя считать, что права у пользователя отсутствуют.

Полученный `LuckPermsHook.Permissions` использует данные с `getStaticQueryOptions()` для текущего сервера. Контексты онлайн-игрока, например мир и регион, в эту проверку не входят. Передавайте результат в `Tools.isPerm(permissions, node, ...)` для проверок в рамках одной операции. Для последующих операций загружайте данные заново.

`setPrefix` и `setSuffix` сначала удаляют все meta nodes соответствующего типа у пользователя, а не только значение HLib. Используйте их только если это ожидаемая политика.

## WorldGuard

После [проверки доступности WorldGuard](#безопасный-шаблон) вызовите `WorldGuardHook.inRegion(location, "spawn")`. Если точка входит в регион `spawn`, можно отправить игроку сообщение через `Informer.send(player, "<yellow>Вы на спавне")`.

`inGlobal(location)` означает отсутствие применимых локальных regions, а не наличие объекта `__global__`. Custom flags регистрируйте в правильной фазе загрузки WorldGuard и обрабатывайте `FlagConflictException`.

## Nexo

Для значка из ресурс-пака передайте в `Color.componentFor(player, template)` тег `<glyph:ID>` с точным идентификатором из конфигурации Nexo. Например, глиф с ID `left-click` записывается как `<glyph:left-click>`. Имя расширения `nexo` относится к интерфейсу PlaceholderAPI. Заголовки `Menu`, имена и описания `ItemBuilder` поддерживают прямые теги глифов и сдвига, например `<shift:-18><glyph:menu_items>`. [Документация Nexo](https://docs.nexomc.com/compatibility/placeholderapi)

`ItemBuilder.setMaterial("namespace:id", player)` разрешает пользовательский предмет через Nexo; также поддерживается Nexo ID без namespace. Registry контента может быть ещё не готов сразу после включения плагина.

`Plugin.Loaded.NEXO` хранит callbacks, но сама библиотека не переводит его в состояние loaded. Подписывайтесь на официальное событие готовности Nexo или вызывайте адаптер после его полной загрузки.

## TAB и CMI

`TABHook.setPrefix` меняет tab prefix и nametag prefix отдельными sync-задачами. При наличии CMI tag prefix дополняется `%cmi_user_glow_code%`. Если передать `null`, HLib пытается восстановить group value через LuckPerms.

## Производительность

Следующие вызовы могут блокировать текущий поток:

- Чтение `ChunkyBorder` border JSON.
- Чтение item config в `NexoHook`.
- Синхронные name/UUID lookup в `LuckPermsHook`.

Переносите файловые и сетевые операции в async-поток, но возвращайте любые изменения Bukkit entity/world/inventory в main thread.