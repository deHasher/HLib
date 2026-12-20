# HLib

[![Build](https://github.com/deHasher/HLib/actions/workflows/build.yml/badge.svg?branch=master)](https://github.com/deHasher/HLib/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/deHasher/HLib?display_name=tag)](https://github.com/deHasher/HLib/releases/latest)
[![GPL-3.0](https://img.shields.io/github/license/deHasher/HLib)](LICENSE)

<img src="https://count.getloli.com/@:hlib?name=%3Ahlib&theme=booru-helltaker&padding=1&offset=0&align=top&scale=1&pixelated=1&darkmode=auto" alt=""/>

HLib - публичная библиотека-плагин с общим API для разработки Minecraft-плагинов. Она собирает в одном JAR работу с цветами и Adventure-компонентами, планировщиком, YAML-конфигурациями, предметами, MySQL/MariaDB, Redis, популярными плагинами и PacketEvents.

Один `HLib.jar` содержит точки входа для Paper и Velocity. HLib устанавливается рядом с вашим плагином и подключается к проекту как `compileOnly`: в свой JAR библиотеку встраивать не нужно.

## Возможности

- MiniMessage, RGB-цвета и градиенты, Adventure `Component`, сообщения, title, action bar и boss bar.
- Единый async-планировщик для Paper/Bukkit и Velocity, а также sync-задачи для Bukkit.
- Типизированные YAML-конфигурации с ключами, комментариями и значениями по умолчанию.
- Создание `ItemStack`, custom model data, item model, NBT и адаптер Nexo.
- Инвентарные меню Paper с кнопками из `ItemBuilder` или `ItemStack`, обработкой кликов и пагинацией.
- Пулы MySQL/MariaDB и Redis, prepared queries, batch и generated keys.
- Адаптеры LuckPerms, Vault, WorldGuard, WorldEdit, TAB, CMI, PlaceholderAPI и других плагинов.
- Предварительная проверка настроенных Bukkit-команд через `HCommandPreflight` и `HCommandBukkit.canExecute` перед оплатой внешнего действия.
- Интеграция PacketEvents: listeners, отправка нативных пакетов, fake armor stand и game-state события.
- Утилиты для cooldown, времени, чисел, опыта, локаций, переводов и версий сервера.
- Общая GeoLite2 City с локалью и обновлением при запуске.

## Требования

Для запуска выберите совместимые версии Java и Paper или Velocity. В Wiki приведены требования к серверу и сборке, а также версии API. Дополнительные плагины устанавливайте для тех интеграций, которые используете. [Таблица совместимости](https://github.com/deHasher/HLib/wiki/Home#поддерживаемая-основа) · [Свойства этой ревизии](gradle.properties)

Совместимость NMS и PacketEvents зависит от версии Paper. Для новых версий Paper могут потребоваться отдельные адаптеры. [Требования Paper](https://docs.papermc.io/paper/getting-started/)

## Установка

1. Скачайте [последний `HLib.jar`](https://github.com/deHasher/HLib/releases/latest/download/HLib.jar).
2. Положите файл в каталог `plugins/` Paper-сервера или Velocity-прокси.
3. Перезапустите платформу и проверьте HLib через `/plugins` или `/velocity plugins`.
4. Скопируйте тот же JAR в `libs/` проекта вашего плагина.

### Файл `build.gradle.kts`

Добавьте HLib поверх уже настроенной зависимости Paper API или Velocity API: локальный JAR не содержит Maven-метаданных и не заменяет API платформы.

```kotlin
dependencies {
	compileOnly(files("libs/HLib.jar"))
}
```

Официальных Maven-координат у HLib пока нет. API используемых hook-плагинов также подключаются отдельно. Не используйте `implementation` и не добавляйте HLib в shadow JAR своего плагина.

### Файл `paper-plugin.yml`

```yaml
dependencies: {server: {HLib: {load: BEFORE, required: true, join-classpath: true}}}
```

### Главный класс Velocity

```java
package com.example.plugin;

import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;

@Plugin(
	id = "example",
	name = "Example",
	version = "1.0.0",
	dependencies = {@Dependency(id = "hlib")}
)
public final class ExamplePlugin {
}
```

## Первый пример

### Файл `ExamplePlugin.java`

```java
package com.example.plugin;

import org.bukkit.plugin.java.JavaPlugin;

public final class ExamplePlugin extends JavaPlugin {
	@Override
	public void onEnable() {
		getServer().getPluginManager().registerEvents(new JoinListener(), this);
	}
}
```

### Файл `JoinListener.java`

```java
package com.example.plugin;

import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class JoinListener implements Listener {
	@EventHandler
	public void onJoin(PlayerJoinEvent event) {
		Informer.send(
			event.getPlayer(),
			Color.component("<gradient:#55ff55:#00aaff>Добро пожаловать в игру!</gradient>")
		);
	}
}
```

На Paper `Informer.send` разбирает шаблон для получателя. На Velocity готовый `Component` выводится сразу, а шаблон для подключённого игрока передаётся по `hlib:main` для разбора на его сервере.

## Документация

- [Быстрый старт](https://github.com/deHasher/HLib/wiki/Getting-Started)
- [Основной API](https://github.com/deHasher/HLib/wiki/Core-API)
- [Инвентарные меню](https://github.com/deHasher/HLib/wiki/Menus) - [размер окна и позиции предметов](https://github.com/deHasher/HLib/wiki/Menus#размер-окна-и-позиции-предметов)
- [Конфигурации](https://github.com/deHasher/HLib/wiki/Configuration)
- [MySQL, MariaDB и Redis](https://github.com/deHasher/HLib/wiki/Databases)
- [Интеграции](https://github.com/deHasher/HLib/wiki/Integrations)
- [PacketEvents и пакеты](https://github.com/deHasher/HLib/wiki/Packets)
- [Каталог классов](https://github.com/deHasher/HLib/wiki/API-Reference)
- [Сборка и решение проблем](https://github.com/deHasher/HLib/wiki/Building-and-Troubleshooting)

## Важные особенности

- PlaceholderAPI необязателен: без него `PlaceholderAPIHook` возвращает исходный текст. Предметы из Nexo требуют установленного Nexo.
- Конфигурации работают через встроенный `StandaloneConfigurationProvider` или вашу реализацию `ConfigurationProvider`.
- Подключения MySQL/Redis создаёт использующий их плагин; SQL-запросы выполняются синхронно.
- Классы `HCommand*` находятся в `net.dehasher.hlib.api.command` и принимают явно переданный `PermissionNode`. После смены пакета обновите импорты и пересоберите потребителей.
- Hook-классы не заменяют сторонние плагины: прямые API-интеграции требуют их классы на сервере и в compile classpath.
- На любой ОС, кроме Windows, HLib проверяет обновление при загрузке. Недоступный сервис приводит к остановке платформы; найденная новая версия автоматически скачивается поверх текущего JAR, после чего платформа также останавливается. `Updater.run(file)` читает ключ загрузки из корневого ресурса `hash` самого обновляемого JAR; отдельный файл конфигурации для него не создаётся.
- PacketEvents устанавливается отдельным плагином; HLib использует нативные wrappers PacketEvents и не содержит собственных packet wrappers. Версию API фиксирует dependency_version_packetevents.

## Сборка из исходников

Для сборки и CI используйте JDK из `java_version_build`. Целевую версию байткода задаёт `java_version_target`, версию JDK для Checkstyle - `java_version_checkstyle`. [Параметры сборки](gradle.properties)

```powershell
.\gradlew.bat clean build
```

```bash
./gradlew clean build
```

Готовый файл появится в `result/HLib.jar`. Полный `build` включает компиляцию, тесты, Checkstyle, SpotBugs и упаковку. Перед публикацией релиза CI выполняет `clean test shadowJar`.

Для запуска [тестов](src/test/java/net/dehasher/hlib) без упаковки выполните `.\gradlew.bat test` на Windows или `./gradlew test` на Linux и macOS. Отчёт открывается в `build/reports/tests/test/index.html`. Тесты работают без игрового сервера и подключения к БД. [Порядок проверки изменений](CONTRIBUTING.md#проверка-кода)

## Обновление документации

Редактируйте корневой README напрямую. Исходники Wiki находятся в `docs/wiki/`. После отправки изменений в `master` GitHub Actions подставляет в страницы Wiki значения из `gradle.properties` и публикует их. [Инструкция для участников](CONTRIBUTING.md)

## Лицензия

HLib распространяется по [GNU GPL-3.0](LICENSE).