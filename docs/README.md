# HLib

[![Build](https://github.com/deHasher/HLib/actions/workflows/build.yml/badge.svg?branch=master)](https://github.com/deHasher/HLib/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/deHasher/HLib?display_name=tag)](https://github.com/deHasher/HLib/releases/latest)
[![Java](https://img.shields.io/badge/Java-bytecode_{{java_version_target}}_%7C_build_{{java_version_build}}-ED8B00?logo=openjdk&logoColor=white)](https://github.com/deHasher/HLib/wiki/Getting-Started)
[![GPL-3.0](https://img.shields.io/github/license/deHasher/HLib)](LICENSE)

<img src="https://count.getloli.com/@:hlib?name=%3Ahlib&theme=booru-helltaker&padding=1&offset=0&align=top&scale=1&pixelated=1&darkmode=auto" alt=""/>

HLib — публичная библиотека-плагин с общим API для разработки Minecraft-плагинов. Она собирает в одном JAR работу с цветами и Adventure-компонентами, планировщиком, YAML-конфигурациями, предметами, MySQL/MariaDB, Redis, популярными плагинами и PacketEvents.

Текущая версия: **{{lib_version_plugin}}**.

Один `HLib.jar` содержит точки входа для Paper и Velocity. HLib устанавливается рядом с вашим плагином и подключается к проекту как `compileOnly`: в свой JAR библиотеку встраивать не нужно.

## Возможности

- MiniMessage, RGB-цвета и градиенты, Adventure `Component`, сообщения, title, action bar и boss bar.
- Единый async-планировщик для Paper/Bukkit и Velocity, а также sync-задачи для Bukkit.
- Типизированные YAML-конфигурации с ключами, комментариями и значениями по умолчанию.
- Создание `ItemStack`, custom model data, item model, NBT и адаптеры ItemsAdder/Nexo.
- Инвентарные меню Paper с кнопками из `ItemBuilder` или `ItemStack`, обработкой кликов и пагинацией.
- Пулы MySQL/MariaDB и Redis, prepared queries, batch и generated keys.
- Адаптеры LuckPerms, Vault, WorldGuard, WorldEdit, TAB, CMI, PlaceholderAPI и других плагинов.
- Предварительная проверка настроенных Bukkit-команд через `HCommandPreflight` и `HCommandBukkit.canExecute` перед оплатой внешнего действия.
- Интеграция PacketEvents: listeners, отправка нативных пакетов, fake armor stand и game-state события.
- Утилиты для cooldown, времени, чисел, опыта, локаций, переводов и версий сервера.
- Общая GeoLite2 City с локалью и обновлением при запуске.

## Требования

| Компонент | Конфигурация проекта |
|---|---|
| Версия HLib | `{{lib_version_plugin}}` |
| Bytecode собственных классов HLib | Java `{{java_version_target}}` |
| Сборка и CI | JDK `{{java_version_build}}` |
| Checkstyle при полном `build` | JDK `{{java_version_checkstyle}}` |
| Paper API при компиляции | `{{dependency_version_bukkit}}` |
| API в `paper-plugin.yml` | `{{api_version_paper}}` |
| Velocity annotation processor | `{{dependency_version_velocity}}` |
| Дополнения | Только для используемых интеграций |

Минимальная серверная платформа — Paper 1.21.11 на Java 25; поддержка Bukkit/Paper ниже 1.21.11 удалена. HLib требует Java 25 и на Paper, и на Velocity. API более новых Paper можно использовать через отдельные версионные адаптеры: наличие Java нужной версии не гарантирует совместимость NMS и PacketEvents. [Требования Paper](https://docs.papermc.io/paper/getting-started/).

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

Строки MiniMessage и готовые компоненты отправляются напрямую на Paper и Velocity.

## Документация

- [Быстрый старт](https://github.com/deHasher/HLib/wiki/Getting-Started)
- [Основной API](https://github.com/deHasher/HLib/wiki/Core-API)
- [Инвентарные меню](https://github.com/deHasher/HLib/wiki/Menus) — [размер окна и позиции предметов](https://github.com/deHasher/HLib/wiki/Menus#размер-окна-и-позиции-предметов)
- [Конфигурации](https://github.com/deHasher/HLib/wiki/Configuration)
- [MySQL, MariaDB и Redis](https://github.com/deHasher/HLib/wiki/Databases)
- [Интеграции](https://github.com/deHasher/HLib/wiki/Integrations)
- [PacketEvents и пакеты](https://github.com/deHasher/HLib/wiki/Packets)
- [Каталог классов](https://github.com/deHasher/HLib/wiki/API-Reference)
- [Сборка и решение проблем](https://github.com/deHasher/HLib/wiki/Building-and-Troubleshooting)

## Важные особенности

- PlaceholderAPI необязателен: без него `PlaceholderAPIHook` возвращает исходный текст. Предметы из ItemsAdder/Nexo требуют соответствующего плагина.
- Конфигурации работают через встроенный `StandaloneConfigurationProvider` или вашу реализацию `ConfigurationProvider`.
- Подключения MySQL/Redis создаёт использующий их плагин; SQL-запросы выполняются синхронно.
- `HCommand*` ограничены фиксированным enum `Permission`; для собственных прав используйте API команд платформы.
- Hook-классы не заменяют сторонние плагины: прямые API-интеграции требуют их классы на сервере и в compile classpath.
- На любой ОС, кроме Windows, HLib проверяет обновление при загрузке. Недоступный сервис приводит к остановке платформы; найденная новая версия автоматически скачивается поверх текущего JAR, после чего платформа также останавливается. `Updater.run(file)` читает ключ загрузки из корневого ресурса `hash` самого обновляемого JAR; отдельный файл конфигурации для него не создаётся.
- PacketEvents устанавливается отдельным плагином; HLib использует нативные wrappers PacketEvents и не содержит собственных packet wrappers. Версию API фиксирует dependency_version_packetevents.

## Сборка из исходников

CI использует JDK {{java_version_build}}. Компиляция использует toolchain JDK {{java_version_build}} и `--release {{java_version_target}}`; Checkstyle запускается на JDK {{java_version_checkstyle}}.

```powershell
.\gradlew.bat clean build
```

```bash
./gradlew clean build
```

Готовый файл появится в `result/HLib.jar`. Полный `build` включает компиляцию, Checkstyle, SpotBugs и создание shadow JAR; тестовых исходников в репозитории нет. CI релиза запускает `clean shadowJar`, поэтому успешный релиз не означает прохождение всех проверок `build`.

## Обновление документации

Исходники: [`docs/README.md`](docs/README.md) и [`docs/wiki/`](docs/wiki/). Версия, Java и параметры API подставляются из [`gradle.properties`](gradle.properties). После смены версии или изменения шаблонов достаточно commit и push: workflow [docs](https://github.com/deHasher/HLib/actions/workflows/docs.yml) автоматически обновит README и GitHub Wiki.

Для локального просмотра результата можно выполнить:

```bash
python scripts/render-docs.py
```

Workflow проверяет результат генерации и сохраняет изменённый README отдельным коммитом на русском. После завершения публикации подтяните автокоммит через `git pull --rebase` перед следующей работой. Подробности — в [инструкции для участников](CONTRIBUTING.md).

## Лицензия

HLib распространяется по [GNU GPL-3.0](LICENSE).