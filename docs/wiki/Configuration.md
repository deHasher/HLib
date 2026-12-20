# Конфигурации

HLib содержит два уровня конфигураций:

1. Объектная модель `net.dehasher.hlib.file.Configuration` - Java-поля превращаются в YAML и обратно.
2. Bukkit-подобный API `net.dehasher.hlib.file.configuration.*` - ручная работа с путями и YAML-секциями.

Для обычного плагина рекомендуется объектная модель с `StandaloneConfigurationProvider`. Один и тот же файловый provider используется на Bukkit/Paper и Velocity; отдельная реализация provider со стороны другого плагина не нужна.

## Текст в YAML

Оформляемый текст использует MiniMessage. Цвет, градиент, действие, подсказку и динамические поля записывают тегами в угловых скобках. В YAML удобно заключить всё значение в двойные кавычки, аргумент тега - в одинарные.

```yaml
greeting: "<prefix> <hover:show_text:'<gray>Профиль игрока'><gold><player></gold></hover>"
```

`<player>` привязывает код конкретного сообщения. `<prefix>` и `<site_url>` предоставляет HLib. Шаблон префикса может задавать цвет для текста сразу после него. Для замены из PlaceholderAPI на Paper используют `<papi:player_name>`. URL, JSON, имена материалов и команды сохраняют синтаксис своего получателя. В шаблоне JDBC поддерживаются `<driver>`, `<address>` и `<database>`. Штатная смена версии YAML не переводит сохранённые значения в MiniMessage. Перед обновлением приведите собственные строки к новому синтаксису. [Подстановка динамических значений](Core-API#цвета-и-компоненты)

## Объектная конфигурация

### Файл `PluginSettings.java`

```java
package com.example.plugin.config;

import net.dehasher.hlib.file.Annotations.Comment;
import net.dehasher.hlib.file.Annotations.Final;
import net.dehasher.hlib.file.Annotations.Key;
import net.dehasher.hlib.file.Configuration;
import net.dehasher.hlib.file.ConfigurationSection;

@Comment("Основные настройки плагина.")
public final class PluginSettings extends Configuration {
	@Final
	@Key("version")
	public String version = "1";

	@Key("messages")
	public Messages messages = new Messages();

	public static final class Messages implements ConfigurationSection {
		@Comment("Сообщение при отсутствии права.")
		@Key("no-permission")
		public String noPermission = "<red>Недостаточно прав.";
	}
}
```

### Файл `ConfigService.java`

```java
package com.example.plugin.config;

import net.dehasher.hlib.file.Configuration;
import net.dehasher.hlib.file.provider.StandaloneConfigurationProvider;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigService {
	public static PluginSettings load(Path dataFolder) {
		Path file = dataFolder.resolve("config.yml");

		PluginSettings settings = Configuration.builder(PluginSettings.class)
			.file(file)
			.provider(StandaloneConfigurationProvider.class)
			.build();

		boolean loaded = settings.load();

		if (!loaded && Files.exists(file)) {
			throw new IllegalStateException("Файл config.yml повреждён или недоступен");
		}

		if (!loaded) {
			settings.save();
			loaded = settings.load();
		}

		if (!loaded) {
			throw new IllegalStateException("Не удалось создать config.yml");
		}

		return settings;
	}

	public static void reload(PluginSettings settings) {
		if (!settings.load()) {
			throw new IllegalStateException("Не удалось перечитать config.yml");
		}
	}
}
```

С `StandaloneConfigurationProvider` можно вызвать `save()` сразу после `build()`. Он запишет текущие значения модели без предварительного чтения и заменит существующий файл. Для загрузки настроек с диска используйте порядок из примера выше.

Если файл отсутствует, недоступен или содержит ошибку YAML, `load()` возвращает `false`. Поля модели сохраняют свои значения, а `getYamlConfiguration()` возвращает пустую конфигурацию. Пустой ключ секции или ключ `null` приводит к ошибке чтения. Для строкового ключа с именем `null` используйте кавычки в YAML. При успешном чтении несовместимый тип отдельного поля даёт предупреждение и сохраняет старое значение этого поля. Проверяйте бизнес-ограничения отдельно.

## Аннотации

| Аннотация          | Поведение                                            |
|--------------------|------------------------------------------------------|
| `@Key("name")`     | задаёт имя YAML-ключа вместо имени поля              |
| `@Comment("text")` | добавляет один или несколько комментариев            |
| `@Final`           | сохраняет поле, но не загружает его значение из YAML |
| `@Ignore`          | полностью исключает поле из загрузки и сохранения    |

Вложенная объектная секция должна реализовывать маркер `net.dehasher.hlib.file.ConfigurationSection` и уже существовать в поле. `null`-секция автоматически не создаётся.

## Правила модели

- Класс конфигурации должен иметь доступный constructor без аргументов.
- Обрабатываются поля, объявленные непосредственно в каждом классе модели; не рассчитывайте на унаследованные config-поля.
- YAML-список можно загрузить в `List` или одномерный массив совместимого типа, например `String[]` или `int[]`. Пустой список создаёт пустой массив. Если хотя бы один элемент несовместим с типом массива, прежний массив остаётся целиком.
- При загрузке поля `Map` объектной модели вложенные YAML-секции рекурсивно становятся вложенными картами с сохранением порядка ключей. Карта содержит только непосредственные дочерние ключи каждого уровня; дополнительные пути вида `item.name` в неё не добавляются. Списки, в том числе списки карт, сохраняют прежний формат. Это правило не меняет низкоуровневый `ConfigurationSection.getValues(true)`: его явный вызов по-прежнему возвращает все вложенные пути.
- Неизвестные ключи будут потеряны при следующем полном `save()`.
- Объект конфигурации и SnakeYAML state не потокобезопасны.
- File I/O синхронный. Не сохраняйте файл в горячем обработчике main thread.
- Каждый вызов `save()` записывает отдельный временный файл рядом с целевым, затем заменяет целевой файл. При ошибке библиотека пытается удалить свой временный файл. Синхронизируйте одновременную запись по одному пути в вызывающем коде.
- Ошибка файловой записи high-level `save()` логируется, но не возвращается вызывающему коду; ошибка сериализации может выбросить исключение.

## Reload

Вызовите `ConfigService.reload(settings)` из примера выше. При успешном чтении `load()` обновит поля существующего объекта. Если файл не удалось прочитать, `reload` выбросит исключение, а прежние значения полей сохранятся.

Для ручного вызова `YamlConfiguration.loadFromString(...)` создавайте новый объект на каждую полную загрузку. Метод сохраняет старые ключи, которых уже нет в новой строке.

## Serializable-объекты

Низкоуровневый YAML API поддерживает `ConfigurationSerializable`. Объект должен вернуть `Map<String, Object>`, иметь alias и один из следующих deserializer-контрактов:

1. Статический `deserialize(Map)`.
2. Статический `valueOf(Map)`.
3. Публичный constructor с `Map`.

### YAML

```yaml
spawn: {"==": "point", "x": 10, "y": 64, "z": -5}
```

Регистрируйте класс через `ConfigurationSerialization.registerClass(...)` до загрузки или передайте его в `ConfigurationBuilder.addSerializable(...)`. При использовании `StandaloneConfigurationProvider` метод `build()` регистрирует класс до чтения файла. Регистрация общая для всех конфигураций в этом загрузчике классов.

## Два интерфейса `ConfigurationSection`

| Полное имя                                                  | Назначение                                                        |
|-------------------------------------------------------------|-------------------------------------------------------------------|
| `net.dehasher.hlib.file.ConfigurationSection`               | пустой marker для вложенных Java-объектов high-level модели       |
| `net.dehasher.hlib.file.configuration.ConfigurationSection` | полный API путей, typed getters, defaults и вложенных YAML-секций |

При ошибочном import код может компилироваться не так, как ожидается, либо не сериализовать вложенный объект.

## Каталог конфигураций плагина

`Tools.reloadFiles(dataFolder, ConfigFiles.class)` принимает enum, реализующий `PluginCfg`, и использует `StandaloneConfigurationProvider`. Для каждой константы `Settings` загрузчик ищет модель сначала в `<пакет enum>.config.Settings`, затем в `<пакет enum>.Settings`, используя classloader самого enum. Если класса нет, файл пропускается.

Каждая модель должна содержать ключ `version`. Если файл успешно прочитан и этого ключа нет, загрузчик переименовывает файл в `<имя файла>.old.<число>` и создаёт настройки по умолчанию. При ошибке чтения существующий файл остаётся на месте. Если чтение, перенос или повторная загрузка созданного файла не удались, загрузчик пропускает вызов `PluginCfg.reload(...)`. Этот метод отвечает за обновление схемы. Для прямой загрузки одной конфигурации достаточно builder из примера выше.

## Собственный `info.yml` HLib

После загрузки HLib создаёт `info.yml` в своём data directory. На Paper/Bukkit типичный путь - `plugins/HLib/info.yml`; на другой платформе используйте каталог данных, предоставленный loader. Это внутренняя конфигурация HLib, но некоторые общие утилиты читают её значения.

| Раздел                     | Для чего используется                                                       |
|----------------------------|-----------------------------------------------------------------------------|
| `version`                  | версия схемы `{{lib_version_info}}`; не изменять                            |
| `console-name`             | отображаемое имя консоли                                                    |
| `server.id`, `server.name` | идентификатор сервера и DB/placeholder namespace                            |
| `placeholders`             | `<prefix>` и `<site_url>`                                                   |
| `admins`                   | fallback-администраторы для `Tools.isPerm`                                  |
| `fake-online`              | расчёт отображаемого online                                                 |
| `headers`                  | JSON с HTTP-заголовками по точному URL для `Informer.url` и `Informer.head` |
| `geoip`                    | HTTPS-источник GeoLite2 City и язык результатов `Tools.getGeo`              |
| `telegram-proxy`           | Общий Telegram transport: тип, адрес, порт и учётные данные прокси          |
| `api-notifications`        | URL и шаблоны callback-сообщений                                            |
| `short-numbers-suffixes`   | правила `ShortNumbersFormatter`                                             |
| `date-time`                | русские формы дат и длительности                                            |

В шаблоне внешних уведомлений `setMessage(template, tags...)` разрешает `<name>` и `<id>` и извлекает показанный текст для поля HTTP `msg`. Метод `setText` сохраняет переданный готовый текст буквально.

`api-notifications` не являются фоновой очередью: `APINotificationController.send` выполняет синхронный HTTP-запрос с большими timeout. Не вызывайте его в server main thread.

По умолчанию `admins` содержит `{{author}}` и `{{author_twink}}`. Перед использованием `Tools.isPerm` настройте список для своего сервера; пустой список отключает этот обход.

`admins` - глобальный fallback для `Tools.isPerm`, если `PermissionNode.isAdminSkip()` возвращает `false`. Он распространяется и на собственные каталоги прав плагинов, реализующие этот интерфейс. При `true` обычная проверка права остаётся обязательной; прямой API платформы не использует этот fallback.

### HTTP-заголовки

Значение `headers` - строка JSON. Ключ верхнего уровня должен точно совпадать с URL запроса после подстановки `<prefix>` и `<site_url>`; значение - объект со строковыми заголовками. Заголовки из аргумента метода имеют приоритет над конфигурацией, совпадение имени заголовка следует правилам HTTP.

Файл `info.yml`:

```yaml
headers: "{\"https://example.com/api\":{\"Authorization\":\"Bearer EXAMPLE_KEY\",\"X-Client\":\"example-plugin\"}}"
```

По умолчанию `headers` пуст. Настройка применяется только к HTTP helper-методам `Informer`; произвольные сторонние HTTP-клиенты её не используют.

## Низкоуровневый YAML API

Пакет `net.dehasher.hlib.file.configuration` повторяет привычную модель Bukkit:

- `MemoryConfiguration` - конфигурация в памяти.
- `YamlConfiguration` - UTF-8 YAML-файл или строка.
- `ConfigurationSection` - `getString`, `getInt`, `getList`, `getObject`, `createSection` и defaults.
- `FileConfiguration` - загрузка/сохранение `File`, `Reader` и строки.

Переданный в `FileConfiguration.load(Reader)` reader закрывается внутри метода. Настройка `YamlConfiguration.options().indent(...)` при прямом API в текущей версии фактически не меняет отступ SnakeYAML dump.