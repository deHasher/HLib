# Сборка и решение проблем

## Зависимости и совместимость 10.0

Сборка использует Gradle 9.9.4, Checkstyle `{{gradle_version_checkstyle}}`, Shadow `{{gradle_version_shadow}}` и плагин SpotBugs `{{gradle_version_spotbugs}}` с анализатором 4.10.5. В `libs/Velocity.jar` находится [Velocity 4.4.1 build 1](https://papermc.io/downloads/velocity). Для компиляции общих классов используются отдельные Paper API `{{dependency_version_bukkit}}` и Adventure `{{dependency_version_adventure}}`. WorldEdit {{dependency_version_worldedit}} подключён через Maven. При сравнении сборок с прежним локальным FastAsyncWorldEdit 1.16-710 и без него все 203 класса совпали побайтово. При проверке 32 ссылок на WorldEdit и WorldGuard с WorldEdit {{dependency_version_worldedit}}, FAWE 2.15.1-SNAPSHOT-1300 или FAWE 2.16.3 отсутствующих сигнатур нет. Старый JAR удалён из `libs`. Доступ к API установленного FastAsyncWorldEdit через `paper-plugin.yml` сохранён.

19 декабря 2026 года на JDK 25 прошли компиляция, Checkstyle для 104 исходников, SpotBugs для 203 классов и Shadow. Списки классов в HTML совпали с файлами классов, XML не содержит замечаний, ошибок анализа или отсутствующих классов. После обновления `Console` и перехода на `RedisClient` с `SET ... EX` компиляция прошла без прежних 23 предупреждений javac. Paper 1.21.11 требует обе перегрузки `sendMessage` с UUID. В `Console` они повторяют пометку `@Deprecated` из `CommandSender` и делегируют отправку перегрузкам без UUID. Потребителям старого API пула необходима [миграция Redis](Databases#redis) и пересборка. В собранном JAR проверены оба JDBC-провайдера, новые зависимости и отсутствие встроенных классов платформ и Adventure. Проверка не включала запуск серверов, подключения к БД и запросы к внешним сервисам.

## Обязательная проверка SpotBugs

После любого изменения проекта обязателен запуск SpotBugs и исправление найденных ошибок; порядок и критерии завершения приведены в [проверке исходников](#проверка-исходников).

3 декабря 2026 года HLib заново прошла `--offline compileJava checkstyleMain spotbugsMain --rerun-tasks --no-build-cache --console=plain` на JBR 25.0.4 и Gradle 9.9.3: все шесть задач выполнены. SpotBugs 4.10.3 проанализировал 197 классов в 17 пакетах; замечаний, ошибок анализа и отсутствующих классов нет. Использован текущий штатный фильтр, новых подавлений и Java-правок не потребовалось. Отчёт - `build/reports/spotbugs/main/spotbugs.html`.

Дополнительно прошёл offline `shadowJar` с отключённой задачей установки; подготовлен `result/HLib.jar`, SHA-256 `d0541154d2b997fb20020ee730f139f8c074c57fa5c1373d8d41aa99a89fe6d8`. В компиляции сохранились два предупреждения deprecated UUID-overloads в `Console`; Gradle сообщает об устаревших возможностях сборки. Это не ошибки SpotBugs. Проверены все 11 Wiki-шаблонов и формат изменённых документов. Установка JAR, запуск платформ, сеть и базы данных не выполнялись.

## Предупреждения IDE в ItemBuilder

`addLore` читает nullable `ItemMeta.lore()` один раз и создаёт изменяемую копию полученного списка либо пустой список. Поэтому проверка `null` относится к тому же значению, которое передаётся в `Lists.newArrayList`.

На Paper 1.21.11 метод `BookMeta.pages(List)` наследуется от Adventure и возвращает `Book`. Начиная с проверенной Paper 26.2 у метода возвращаемый тип `BookMeta`. Изменение JVM-сигнатуры делает старый вызов несовместимым. Для подписанных книг `setBookPages` и `setBookPageComponents` очищают список через `WritableBookMeta.setPages`, добавляют компоненты через `BookMeta.addPages` и применяют метаданные с проверкой `setItemMeta`. Сигнатуры сверены на Paper 1.21.11, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 и 26.4.1.

3 декабря 2026 года для прежней реализации через `pages(List)` прошли offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` без установки. Остались два прежних предупреждения deprecated API в `Console`. Целевой JVM-стенд прошёл 39 утверждений: чтение пустого и заполненного lore ровно один раз, сохранение существующих компонентов, повторная сборка, MiniMessage и готовые страницы, строковая ветка книги с пером, полная замена и очистка страниц, снимки входных списков. Проверка записи результата `pages` покрывает как тот же, так и другой возвращённый `BookMeta`. На предыдущем JAR проверка однократного чтения lore воспроизводила отказ.

Стенд использует настоящий собранный `ItemBuilder` и подставные платформенные объекты; живой сервер, CraftBukkit и клиент не запускались. Публичный API не менялся, поэтому компиляция потребителей и прежний набор из 95 утверждений повторно не выполнялись. Проверены все 11 Wiki-шаблонов и формат изменённых файлов. Материалы: `%TEMP%/hlib-itembuilder-lore-books-20261203`. SHA-256 `result/HLib.jar` этой проверки: `dad65b0520bb7962c171363c8475f52f008a485234b061970c166a07a0527f44`.

## Расширение ItemBuilder

`ItemBuilder` использует снимок исходного предмета и упорядоченные операции. Добавлены копирование `ItemStack`, профили голов, цвета и узоры баннеров/щитов, броня, зелья, фейерверки, книги, карты, компасы, содержимое предметов, атрибуты, PDC, NBT и Paper data components. [Контракт и примеры](Core-API#предметы)

Прежний `Tools.headModify` удалён без адаптера. `addPattern` и `addItemFlag` теперь возвращают `ItemBuilder`: после обновления требуется пересборка потребителей. Для методов удалённого и переработанного кода убраны три устаревшие точечные записи SpotBugs; `ItemBuilder` проверяет результат `setItemMeta`, новых подавлений не добавлено. Прежнее точное исключение `ItemsController.toggleGlowing` сохранено.

3 декабря 2026 года прошли offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` на JBR 25.0.4; артефакт создан без установки. В компиляции остались только два прежних предупреждения deprecated UUID-overloads в `Console`. Все 11 Wiki-шаблонов проверены, четыре примера из раздела предметов скомпилированы.

Изолированный JVM-стенд прошёл 95 утверждений, выполняя настоящий собранный `ItemBuilder` против подставных ItemStack/ItemMeta/PDC/Profile и платформенных сервисов. Проверены независимость исходного предмета, результатов и копий шаблона, сохранение UUID/имени/исходного свойства `textures`, нормализация текстур, узоры и цвета, отложенный материал, типизированные редакторы, block state, PDC, NBT и data components, GUI-маркер, сброс моделей/glint, полная выдача с дополнением стопок и отказ без частичного изменения инвентаря. В байткоде итогового JAR метода `headModify` нет. Реализация CraftBukkit, настоящая NBT-сериализация и отображение клиентом этим стендом не проверяются. MinecraftServer, plugin startup, сеть и базы данных не запускались. Материалы проверки и `summary.json` находятся в `%TEMP%/hlib-itembuilder-20261203`. SHA-256 `result/HLib.jar`: `0fbaf1b07c8cac15b1508c018bc54f9079e62d898ca83f7d7edd36e887fc92d6`.

## Пакет API команд

Четыре класса `HCommandBukkit`, `HCommandVelocity`, `HCommandAnimatedBukkit` и `HCommandPreflight` расположены в `net.dehasher.hlib.api.command`. Вложенные типы `HCommandPreflight` перемещены вместе с классом. Для потребителей требуется смена импортов и повторная компиляция; адаптеров по прежнему пути нет. Методы, конструкторы и игровая логика сохранены.

3 декабря 2026 года после переноса прошли offline `compileJava` и `checkstyleMain` на JBR 25.0.4 / Gradle 9.9.3. Сравнение со снимком перед переносом подтвердило, что во всех четырёх исходниках изменилась только строка `package`. В `build/classes/java/main` присутствуют семь классов нового пакета, классов по прежнему пути нет. Проверены все 11 Wiki-шаблонов; сохранены два deprecation-предупреждения в `Console`. SpotBugs и поведенческие проверки команд для этого переноса повторно не запускались. Упаковка и установка JAR, запуск платформ, сеть и базы данных не выполнялись.

## Проверка предметных интеграций

Пользовательские материалы `ItemBuilder` разрешаются через Nexo, а обычные материалы и fallback - через Bukkit `Material`. Каталог готовности контента содержит только `Plugin.Loaded.NEXO`; callbacks и преобразование модели Nexo сохранены. Актуальный перечень адаптеров приведён в [интеграциях](Integrations#каталог-hook-классов).

3 декабря 2026 года на JBR 25.0.4 и Gradle 9.9.3 прошли offline `compileJava`, `processResources` и `checkstyleMain`, а также проверка всех 11 Wiki-шаблонов. Первый `spotbugsMain` завершился с четырьмя `RV_RETURN_VALUE_IGNORED_NO_SIDE_EFFECT` на вызовах `ItemStack.setItemMeta` в `ItemBuilder.build`, `ItemBuilder.hideFlags`, `Tools.headModify` и `ItemsController.toggleGlowing`.

Проверка исходника и байткода используемого Paper API 1.21.11 подтвердила ложное срабатывание: `setItemMeta` делегирует работу серверному `craftDelegate`, реализация которого не входит в API JAR. Этот метод меняет метаданные предмета, а не только возвращает значение. Сам Paper `editMeta` вызывает `setItemMeta` без проверки его boolean-результата. Во всех четырёх местах библиотеки метаданные получены от того же предмета. [Контракт Paper](https://jd.papermc.io/paper/1.21.11/org/bukkit/inventory/ItemStack.html#setItemMeta(org.bukkit.inventory.meta.ItemMeta))

На том этапе в `config/spotbugs/suppressions.xml` было добавлено точное исключение: только `RV_RETURN_VALUE_IGNORED_NO_SIDE_EFFECT`, вызов `setItemMeta(ItemMeta): boolean` с ролью `METHOD_CALLED` и четыре перечисленные сигнатуры методов библиотеки. Оно не отключает проверку других методов, перегрузок, вызовов или типов предупреждений. Java-код и поведение API не изменены. [Формат фильтров SpotBugs](https://spotbugs.readthedocs.io/en/latest/filter.html)

После исправления прошёл полный offline `check shadowJar` на Java 25 с отключённой задачей копирования артефакта. `spotbugsMain` повторно проанализировал 198 классов: ноль замечаний и ошибок анализа. Изолированная проверка настоящего SpotBugs `Filter` прошла 48 утверждений: четыре точных совпадения, отсутствие их подавления старым фильтром и сохранение предупреждений для других вызываемых методов, типов ошибок, ролей и сигнатур. `compileJava`, `checkstyleMain` и `shadowJar` были актуальны; тестовых исходников нет (`NO-SOURCE`). Все 11 Wiki-шаблонов проверены. Отчёты сохранены в `%TEMP%/hlib-spotbugs-itemmeta-20261203`; серверы, плагины, сеть и базы данных не запускались, установка JAR не выполнялась.

## Каталоги прав и задержек

Служебные типы библиотеки называются `data.Cooldown.SYSTEM_COMMAND` и `data.Cooldown.HLIB_PERFORMANCE`: общий механизм команд использует `SYSTEM_`, сбор метрик принадлежит HLib. Оба типа сохраняют `strict == false` и не записываются в SQL. Правила общих ключей и исключение `REQUESTOR_*` описаны в [основном API](Core-API#cooldown). После добавления префиксов на версии 8.6 повторены offline `compileJava`, `checkstyleMain`, `shadowJar` с отключённым копированием артефакта и проверка 11 Wiki-шаблонов; поведенческие fixtures и SpotBugs для этого изменения не запускались.

HLib предоставляет `PermissionNode`, `CooldownKey` и `MySQLTable` в пакете `net.dehasher.hlib.api`, а локальные каталоги плагинов реализуют эти интерфейсы. Командные классы принимают типизированное право явно. Собственные служебные константы библиотеки находятся в `data.Permission` и `data.Cooldown`; общий каталог прав потребителей и `Cooldowner.Type` удалены. Требуется пересборка потребителей, включая вызовы `MySQL.query(MySQLTable)`; описание перехода и примеры - в [основном API](Core-API#базовые-классы-команд).

Прошли offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` на Java 25 с отключённым копированием артефакта. Проверка обязательного права команды выполняется до `super()` в стабильном синтаксисе Java 25, поэтому неуспешный constructor не публикует частично созданный объект. Сохранились только два прежних предупреждения deprecated UUID-overloads в `Console`.

Изолированная JVM с `-Xverify:all` выполнила 74 assertions на настоящих `Tools`, `Cooldowner`, `Requestor` и трёх базовых классах команд из собранного JAR. Проверены Bukkit/Velocity права с обычным grant, admin fallback, запретом fallback, null и суффиксами; независимость права от имени команды и aliases; отказ/успех команды, cooldown, лимит и обходы; отклонение null-права до регистрации; одинаковые ключи типов из разных enum, время в миллисекундах, истечение, восстановленный strict-ключ и планирование SQL; accept/cancel/истечение запроса. DNS, сервер, игроки, scheduler, переводы, форматирование и доставка сообщений представлены управляемыми подменами. SQL callbacks не выполнялись, игровые платформы, плагины и сеть не запускались. Все 11 Wiki-шаблонов прошли проверку генератора. После переноса интерфейсов в `api` и переименования внутреннего каталога в `Permission` проверки повторены на HLib 8.6. Итоговый JAR содержит три интерфейса в `api`, `data.Permission` и `data.Cooldown`; классов контрактов по прежним путям и прежнего имени каталога нет. Metadata Paper и Velocity содержит версию 8.6. После окончательного переименования каталога задержек в `Cooldown` повторены `compileJava`, `checkstyleMain` и `shadowJar`, проверены новые имена классов и metadata JAR. Поведенческие 74 assertions и SpotBugs после этого механического переименования повторно не запускались.

## Текстуры и выдача ItemBuilder

`ItemBuilder` дополнен `normalizeHeadTexture`, `setHeadTexture`, `setGuiItem`, `clearName`, `canGive` и `give`; контракт описан в [основном API](Core-API#предметы). Прошли offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` на Java 25 с отключённым копированием артефакта. Сохранились два прежних предупреждения deprecated UUID-overloads в `Console`.

Изолированные JVM с `-Xverify:all` выполнили 95 проверок итогового API: 75 - разбор и нормализация HEX/Base64, копирование builder и расчёт размещения; 20 - настоящие `build`, `canGive` и `give` с подставными инвентарём, метаданными, Color/Tools/NBT. Проверены хеши короче и длиннее 64 символов, недопустимые URL, стабильная идентичность профиля, обычные предметы без вызова создания GUI-маркера, сохранение стандартного GUI-режима, заполнение стопок, пределы предмета и инвентаря, отказ без частичного изменения, повторная проверка изменившегося инвентаря и основной поток. Подставной ItemStack не проверяет реализацию CraftBukkit или NBT-сериализацию. Сервер, startup, сеть и базы данных не запускались.

## Проверка инвентарных меню Paper

HLib 7.14 с фабриками `Menu.create(...)` и `ItemBuilder.create(...)` собрана на JDK 25 для Paper API 1.21.11. Прошли `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar`. SHA-256 проверенного JAR `654097e700b33a13ac51088ef05bd29947a8fffc48a7673f1bac9ce72dc56539`.

Изолированный стенд выполнил 304 проверки против этого JAR с подставными игроками, инвентарями и очередью тиков. Проверены независимые окна двух игроков с одинаковыми кнопками, обе формы заголовка, создание и копирование шаблонов предметов, привязки кнопок, типы кликов, Creative и drag, листание, смена окна, отмена открытия и отключение владельца. Отдельно проверены три приоритета кликов и drag, принятие ранее отменённых событий, отдельные и фоновые привязки пустых слотов, блокировка кнопок и повторное открытие того же инвентаря с отбрасыванием устаревших действий. Оба примера из [руководства по меню](Menus), вызов для всех онлайн-игроков и пример [сборки предмета](Core-API#предметы) скомпилированы. Компилятор отклонил оба прямых вызова конструкторов ItemBuilder из внешнего класса. Отдельно проверена загрузка точки входа Velocity и планировщика в classloader без Bukkit. Живой сервер и игровой клиент в проверке не участвовали.

## Проверка PlasmoVoiceHook

16 ноября 2026 года добавлен `PlasmoVoiceHook.hasVoiceChat(PlasmoVoiceServer, Player)`. API Plasmo Voice {{dependency_version_plasmovoice}} подключён как compileOnly, Paper descriptor разрешает необязательную зависимость и общий classpath. Версия HLib остаётся {{lib_version_plugin}}. Контракт описан в [Интеграциях](Integrations#plasmo-voice).

На JDK 25 прошли штатные offline compileJava, checkstyleMain, spotbugsMain и shadowJar с отключённой задачей копирования артефакта: семь задач, шесть выполнены и одна актуальна. Сохранились два прежних предупреждения deprecated UUID-overloads в Console и предупреждение Gradle о deprecated features. Результат - result/HLib.jar, SHA256 `e8af9fa09d62e725c39bc00131ccc75acc94023f34d0ed783603b5e3d9a9aca8`; установки в рабочие plugins не было.

Отдельная JVM с -Xverify:all и настоящим итоговым JAR прошла 26 утверждений: null API/игрок, offline, отсутствие голосового игрока, false/true соединения, UUID lookup, отсутствие кэширования и обращений к состоянию mute/громкости. Менеджер и игроки API подставные; живое UDP-соединение не создавалось. Изолированный classloader без Bukkit и Plasmo Voice загрузил hook и прочитал прежнюю permission-константу. Проверены optional/load/join-classpath в итоговом descriptor и отсутствие встроенных su.plo API-классов. Стенд, result.json и hashes.json находятся в `%TEMP%/hlib-plasmovoice-hook-20261116`. Plugin entrypoints, игровой сервер, сеть и БД не запускались.

## HLib 7.4: общий каталог регулярных выражений

В `data.CompiledPattern` добавлены девять констант для общих placeholders, аргументов команд, HTML, свойства `segment_amount`, идентификаторов, HEX-строк и namespaced keys. Старые константы, их порядок и API сохранены; новые значения добавлены в конец enum. Контракты и примеры приведены в [Core API](Core-API.md#общие-регулярные-выражения).

12 ноября 2026 года на JDK 25 и Gradle 9.8.2 выполнены offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` с отключённой задачей копирования артефакта: успешно, 7 задач, из них 6 выполнены и одна актуальна. Артефакт - `result/HLib.jar`, SHA256 `9b611f02bf4f8cdaaa7b5233366bf9c28ea2c1b867ce4492c3ab85a2ff6f6139`. В рабочие `plugins` он не копировался. Сохранились два прежних предупреждения deprecated UUID-overloads в `Console` и предупреждение Gradle о deprecated features.

Отдельный Java 25 runner с `-Xverify:all` загрузил настоящий `CompiledPattern` из итогового JAR и прошёл 105 assertions: длина и алфавит идентификаторов, регистр и длина HEX, namespace/path, Unicode и запрещённые символы аргументов команд, группы placeholders и HTML, HTML entities, чтение и `replaceFirst` свойства `segment_amount`, имя игрока и порядок enum. Runner и результат находятся в `%TEMP%/hlib-compiled-patterns-20261112`, журнал Gradle - `%TEMP%/hlib-compiled-patterns-build.log`. Проверка не запускала HLib entrypoints, сервер, прокси, сеть или БД.

`python scripts/render-docs.py` и `python scripts/render-docs.py --check` обновляют и проверяют README/Wiki для версии 7.4. Результаты компиляции и изолированного runner не заменяют проверку на установленной серверной платформе.

## Потребители удалённых NMS-обёрток

После упрощения владельцем `data/NMS.java` класс `ItemsController` использует `Enchantment.LUCK_OF_THE_SEA` и `InventoryView.getItem(rawSlot)` напрямую. `NMS.java`, поиск версии, разрешение звуков и пакетные константы этой правкой не изменены. Публичные методы `ItemsController`, условия подсветки и параметры чтения слота сохранены.

На Java 25 успешно выполнены offline `compileJava`, `checkstyleMain`, `spotbugsMain` и `shadowJar` с отключённым копированием артефакта: 7 задач, 6 выполнены и одна актуальна; копирования в рабочие `plugins` нет. Два предупреждения UUID-overrides в `Console` не относятся к NMS и в этой задаче не исправлялись. Итоговый HLib JAR имеет SHA256 `a88a4005abfa69529d5e8c28c2b0f46a0d91d0eec5d49bf2d7ad2693808e3a6f`. Проверка конечных JAR не обнаружила старой `NMS$Inventory` и обращений к удалённым NMS-членам. Сервер, игровые события, БД и клиент не запускались.

## Сборка из исходников

### Требования

- Git.
- JDK {{java_version_build}} для Gradle Java toolchain и сборки, как в CI.
- JDK {{java_version_checkstyle}}, доступный Gradle toolchains, для Checkstyle при полном `build`.
- Доступ к Maven Central, PaperMC и репозиториям optional API.
- Локальные compile-only JAR из каталога `libs/`, уже присутствующие в репозитории.

Версии Java берутся из `gradle.properties`: `java_version_target={{java_version_target}}`, `java_version_build={{java_version_build}}` и `java_version_checkstyle={{java_version_checkstyle}}`. Собственные классы HLib компилируются с `--release {{java_version_target}}` и bytecode Java {{java_version_target}}; это не гарантия, что все включённые библиотеки и сторонние плагины имеют такой же bytecode.

Paper compile dependency: `{{dependency_version_bukkit}}`. Единственный серверный дескриптор `paper-plugin.yml` объявляет Paper API `{{api_version_paper}}`. Velocity API для компиляции берётся из подготовленной копии актуального `libs/Velocity.jar`, версия annotation processor - `{{dependency_version_velocity}}`.

### Совместимость Adventure

Задача `velocityCompileJar` создаёт `build/dependencies/Velocity-compile.jar` без встроенных `net/kyori/**`, включая multi-release варианты. Этот файл подключается как `compileOnly`; исходный `libs/Velocity.jar` не изменяется и не откатывается. BOM Adventure `{{dependency_version_adventure}}` задаёт отдельные Maven-зависимости компилятора. Эта версия нужна общему Bukkit/Velocity classpath: современный `Velocity Player` наследует `PlayerHeadObjectContents.SkinSource`, которого нет в старой Adventure 4.8.1. Adventure и подготовленный Velocity не включаются в HLib; при запуске их предоставляет платформа.

Это предотвращает скрытую компиляцию против Adventure 5 из полного JAR прокси. Минимальный Bukkit/Paper - 1.21.11; проверки Adventure от старых серверов не используются для выбора поведения. `Component.decorationIfAbsent(...)` доступен на всей поддерживаемой серверной платформе и вызывается без проверки версии. Внешний полный `Velocity.jar` по-прежнему нельзя использовать вместо подготовленной compile-копии.

Транзитивные `org.bukkit:bukkit` и `org.spigotmc:spigot-api` исключены из конфигураций во избежание конфликта с Paper API.

### Память и параллелизм сборки

В `gradle.properties` включены daemon, build cache и параллельная сборка, разрешены 32 workers; предел heap Gradle остаётся `-Xmx24g`. Максимальный heap не означает постоянного выделения всего объёма памяти. Configuration cache выключен.

В `build.gradle.kts` отдельно заданы параметры JVM для всех задач анализаторов:

| Анализатор | Начальный heap | Максимальный heap |
|---|---|---|
| SpotBugs | `128m` | `2g` |
| Checkstyle | `64m` | `512m` |

Явные лимиты предотвращают выбор слишком большого heap анализатором по объёму оперативной памяти компьютера. Компиляция, упаковка и проверки остаются включёнными. Память native-кода, metaspace и других процессов в эти пределы не входит.

HLib состоит из одного Gradle-проекта без подпроектов; отдельный сервис ограничения межпроектного параллелизма здесь не требуется. 32 workers задают верхний предел доступных Gradle workers, а не гарантируют одновременное выполнение 32 задач. Фактическая скорость зависит от графа задач, состояния кэша и нагрузки компьютера.

16 ноября 2026 года параметры проверены на JBR 25 и Gradle 9.9.1 в изолированной копии `%TEMP%/hlib-build-memory-20261116-10vayf_q/HLib`. Полный offline `build` с `--rerun-tasks --no-build-cache` и отключённой задачей копирования артефакта прошёл за 1 минуту 3 секунды: восемь задач выполнены, включая компиляцию, Checkstyle, SpotBugs и Shadow. Лог подтвердил 32 worker leases, `-Xmx24g` daemon и указанные выше параметры обоих анализаторов. Повторный обычный `build` без изменений завершился за 7 секунд: все восемь задач `UP-TO-DATE`. Это проверка полного и инкрементального запуска; сравнение скорости до и после изменения лимитов не выполнялось. Тестовых исходников нет, поэтому `test` имеет статус `NO-SOURCE`.

Входные исходники и build scripts сверены по SHA-256, проверочный JAR цел, ранее существующие JAR не заменялись. Сохранились два прежних deprecation-предупреждения в `Console` и предупреждение `Configuration.setVisible` внутри SpotBugs Gradle plugin. Шаблоны документации прошли `python scripts/render-docs.py --check`. Plugin startup, сервер, сеть и БД не запускались; логи находятся в `verification.log` и `incremental.log` указанного стенда.

### Windows

```powershell
git clone https://github.com/deHasher/HLib.git
Set-Location HLib
.\gradlew.bat clean build
```

### Linux и macOS

```bash
git clone https://github.com/deHasher/HLib.git
cd HLib
chmod +x gradlew
./gradlew clean build
```

Результат: `result/HLib.jar`.

`build` зависит от `shadowJar`. Перед компиляцией Gradle копирует Java-файлы в generated sources и заменяет токены `${...}` значениями из `gradle.properties`. Тем же способом заполняются `paper-plugin.yml` и Velocity metadata.

### Проверка исходников

После любых изменений проекта до завершения задачи обязательно запускайте SpotBugs на актуальных скомпилированных исходниках и исправляйте все найденные ошибки, включая прежние. После исправлений повторяйте анализ до отсутствия замечаний. Отключение задачи, `ignoreFailures` или широкие исключения не заменяют исправление; для подтверждённого ложного срабатывания нужны отдельное обоснование и максимально точный фильтр. Ошибки анализатора, отсутствующие классы и невозможность запуска указывайте как ограничение проверки, а не как успешный результат. Это обязательное правило также закреплено в [CONTRIBUTING.md](https://github.com/deHasher/HLib/blob/master/CONTRIBUTING.md).

Для компиляции и статического анализа без упаковки JAR:

```powershell
.\gradlew.bat compileJava checkstyleMain spotbugsMain --offline
```

Команда запускается из каталога HLib и обновляет результаты проверки в `build/`. Режим `--offline` требует уже закэшированных зависимостей. Задачи не запускают плагины и не устанавливают JAR на сервер. Отчёт SpotBugs находится в `build/reports/spotbugs/main/spotbugs.html`. Для принудительного повторного анализа без использования результатов build cache добавьте `--rerun-tasks --no-build-cache`; проверяйте отчёт и сообщения анализатора, а не только статус компиляции.

## Что входит в JAR

Shadow JAR включает Jedis, Redis AuthX, JSON-java, Commons Pool, HikariCP, Gson, SnakeYAML, MySQL Connector/J с Protobuf, MariaDB Connector/J, GeoIP2/MaxMind, Jackson с модулем JSR-310, NBT API, dnsjava, Vorbis, CommonMark и Apache HttpClient {{dependency_version_httpclient}} с HttpCore 5 и HTTP/2. Shadow объединяет `META-INF/services`, в том числе записи обоих драйверов в `java.sql.Driver`. Только NBT API переносится в пространство имён HLib. SLF4J предоставляет платформа.

Paper, Velocity, PacketEvents и API hook-плагинов являются `compileOnly` и внутрь HLib не входят. Используйте официальные дистрибутивы и соблюдайте лицензии сторонних компонентов; файлы из `libs/` не являются runtime-набором для копирования на сервер.

Корневой entry `hash` копируется из `src/main/resources/hash` и содержит UTF-8 строку для запроса скачивания обновления. Оба platform entrypoints HLib используют одно значение; оно удалено из Java-исходников. Ресурс не извлекается в data directory.

## Правила Java при изменениях

Рабочие инструкции закреплены в [`CONTRIBUTING.md`](https://github.com/deHasher/HLib/blob/master/CONTRIBUTING.md). Для новых и текущих изменённых Java-файлов целиком используются следующие правила; остальной legacy-код не переписывается попутно:

- Изменяемые списки создаются через `Lists.newArrayList(...)`, неизменяемые - через `List.of(...)`, `List.copyOf(...)` или `Stream.toList()` по контракту.
- Вместо `for` для коллекций используется `.forEach(...)`. Ранний отказ или поиск выражается через `anyMatch`, `allMatch`, `findFirst` и другие подходящие операции stream, сохраняя порядок и остановку без `AtomicBoolean` и исключений для управления обходом.
- Вместо `String.join(...)` используется `Tools.join(CharSequence delimiter, Object... elements)`. Он поддерживает объекты и раскрывает `Collection<?>` на один уровень, но не произвольный `Iterable`: такой источник сначала преобразуется в коллекцию. Массивы примитивов также требуют отдельного преобразования элементов.
- Для массивов объектов вместо `Arrays.stream(array)` используется `Stream.of(array)`. Для `int[]`, `long[]`, `double[]` выбираются `IntStream.of`, `LongStream.of`, `DoubleStream.of`; другие примитивные массивы обходятся через подходящий доступ по индексу, например `IntStream.range`. `Stream.of(primitiveArray)` не является обходом его элементов.
- Для простых DTO предпочитается `record`, если сохраняются логика, идентичность, ограничения API и приемлемая производительность. Неизменяемость ссылок компонентов не заменяет защитную копию вложенных коллекций; объекты с изменяемым состоянием, наследованием или обязательным закрытым конструктором публичного API остаются обычными классами.
- Тривиальные геттеры и сеттеры создаются через Lombok `@Getter`/`@Setter`, включая явные аннотации статических полей: аннотации класса на них не действуют. Доступность сохраняется; внутреннее состояние использует `AccessLevel.PRIVATE`, `final`-поля имеют только геттер. Обращение к состоянию идёт через эти методы, кроме инициализации. Публичный API и видимость mutable-объектов не расширяются. Методы с валидацией, вычислениями, защитным копированием или побочными эффектами остаются явными, у record используются нативные методы компонентов.
- При сравнении строк вызывайте `equals` и `equalsIgnoreCase` у проверяемого значения. Литерал, константу или её строковое представление передавайте аргументом. При перестановке сохраняйте исходное выражение и способ сравнения, например `value.equalsIgnoreCase("true")`, `object.equals(Boolean.TRUE.toString())` и `object.equals(Boolean.FALSE.toString())`. Не заменяйте константы литералами. Для возможного `null` сохраняйте прежний результат. Выражения с побочными эффектами вычисляйте один раз.
- Для изменения регистра строк обязательны `.toUpperCase()` и `.toLowerCase()` без аргументов. Передача `Locale.ROOT` в `toUpperCase` или `toLowerCase` запрещена.
- Отладка выводится только через `Tools.debug(player, message)`; для консоли используется `Tools.debug(null, message)`. Logger любого уровня, `System.out` и `System.err` для отладочных сообщений запрещены.
- Обычные сообщения игроку или в консоль отправляются только через `Informer.send(player, message)` или `Informer.send(message)` соответственно. `Color.component(...)` создаёт компонент, отправка выполняется через `Informer.send(...)`. Для title, action bar и boss bar используются API соответствующих специальных каналов.

### Историческая проверка зависимостей до перехода на Paper 1.21.11

В HLib 6.30 изменены только зависимости сборки; Java-код сообщений и переводов сохранён. Отдельная копия в `build/verification/adventure-dependencies/isolated/HLib` прошла `compileJava`, экспорт compile classpath и `shadowJar` с отключённым копированием артефакта: 127 Java-исходников, 211 собственных классов. Компилятор выдал 14 предупреждений о deprecated API; ошибок компиляции не было. Checkstyle и SpotBugs в этой проверке не запускались.

В compile classpath подтверждён единственный `Component.class` из Adventure {{dependency_version_adventure}}. Производный Velocity не содержит Kyori; исходный `libs/Velocity.jar` сохранён без изменения. В новом Shadow JAR нет классов Kyori или Velocity, Bukkit/Paper/Velocity metadata содержат версию 6.30. Снимок 149 исходных файлов, scripts и локальных зависимостей сверён по SHA-256.

В изолированных JVM классы цветов и регулярных выражений HLib 6.30 проверены на Adventure 4.8.1, 4.13.1, 4.26.1 и 5.2.0: legacy-цвет, HEX, извлечение plain text, `Component.empty().toBuilder()`, кнопка с click/hover и `build()` прошли на всех четырёх версиях. Для этих проверок загружались только два класса HLib и нужные библиотеки, без Tools и plugin entrypoints. Статический разбор 20 уникальных Kyori references новых классов повторно подтвердил: относительно 4.8.1 остаются только описанные выше два обращения с платформенным/версионным ограничением; новых незащищённых ссылок нет.

Артефакт проверки находится в `build/verification/adventure-dependencies/isolated/HLib/result/HLib.jar`; отчёты - `results.json`, `abi-results.json`, `source-hashes.json` и `compile.log` в каталоге проверки. Обычный `result/HLib.jar` и серверные JAR не заменялись. Сеть, БД, updater, startup плагинов и игровые серверы не запускались; совместимость остальных API HLib этими проверками не заявляется.

## MiniMessage в HLib 8.0

В HLib 8.0 преобразование строк и компонентов выполняет `net.dehasher.hlib.Color`. Потребителей прежнего класса цветов и методов подготовки текста в `Informer` нужно пересобрать. Версия `info.yml` - 2.0. Синтаксис собственных шаблонов описан в [конфигурациях](Configuration#текст-в-yaml).

На JDK 25 прошли offline-компиляция, Checkstyle, SpotBugs и упаковка Shadow JAR. В изолированной JVM 67 проверок охватили именованные цвета, градиенты, данные игрока в теле сообщения и подсказке, повторный разбор ограниченного оформления, перенос завершающего цвета префикса, буквальный знак параграфа в тексте, URL, команде и insertion. Подставной источник PlaceholderAPI проверил сохранение цвета внешнего значения, сброс цвета после запасного значения, один вызов на имя и валидацию команд. Для CMI проверены обычный текст, цветные подстановки, исходная и итоговая цель после локальных параметров или PlaceholderAPI, отклонение повторных токенов и сохранение тегов Nexo внутри градиента. Отдельно проверены создание и чтение стандартного YAML и разбор на classpath Velocity без Bukkit. В игровом клиенте отображение шрифтов Nexo и работа реальных expansions требуют отдельной проверки.

## Проверки проекта

Основные задачи сборки:

```text
generateTokenizedJava + velocityCompileJar → compileJava
processResources → classes → jar / shadowJar
checkstyleMain + spotbugsMain + test → check
assemble + check + shadowJar → build
```

Тестовых исходников в `src/test` нет, поэтому стандартная задача `test` не выполняет тесты. Полный `build` включает Checkstyle и SpotBugs. Успех этих проверок не подтверждает совместимость каждой интеграции с реальным сервером.

Workflow `build` запускает `clean shadowJar` на Temurin {{java_version_build}}, создаёт или обновляет release и принудительно перемещает тег `v<version>` на текущий commit. Один и тот же version tag не следует считать неизменяемым артефактом. Этот workflow не запускает `checkstyleMain`, `spotbugsMain` и тесты.

## Сетевое поведение при загрузке

При загрузке класса `Tools` выполняется синхронная DNS-проверка режима разработки. На системах, отличных от Windows, entrypoint дополнительно проверяет `{{url_site_api}}/plugins`.

Если проверка обновления не вернула данные, HLib вызывает shutdown всей платформы. При наличии новой версии HLib скачивает JAR, заменяет текущий файл и также завершает платформу для перезапуска. В `info.yml` нет флага отключения updater.

Разрешите исходящие DNS/HTTPS-запросы и заранее проверьте доступность endpoint в закрытой сети.

`Updater.run(String file)` сначала читает корневой entry `hash` из указанного JAR. Применяется UTF-8 и `String.strip()` к внешним пробельным символам; пустой результат считается ошибкой. Отсутствующий entry, directory вместо ресурса и ошибка чтения дают сообщение через `Informer.send` и `false` до создания/удаления `.tmp` и HTTP-загрузки. Поток ресурса и `JarFile` закрываются до замены JAR. Старого overload с аргументом hash больше нет. Отдельный `Updater.check` по-прежнему выполняет запрос версии; описанный порядок относится к `run`.

После загрузки `info.yml` HLib запускает асинхронное обновление GeoLite2 City. Источник `geoip.download-url` должен отдавать файл MMDB напрямую по HTTPS. Сбой GeoIP не останавливает платформу: прежняя рабочая база остаётся в памяти и на диске, если существовала. При первом запуске без базы `Tools.getGeo` возвращает `null` до успешной загрузки. Внешний источник может быть недоступен или содержать старую копию; это не подтверждает успешное обновление данных MaxMind.

## Частые проблемы

| Симптом | Причина | Решение |
|---|---|---|
| `UnknownDependencyException: HLib` | HLib не установлен или имя зависимости неверно | Положите `HLib.jar` в корень `plugins/`, объявите `HLib` в descriptor и полностью перезапустите сервер |
| Класс HLib компилируется, но недоступен на Paper | Paper plugin classpath изолирован | Добавьте `dependencies.server.HLib` с `join-classpath: true` |
| Плейсхолдеры PAPI остались в тексте | PlaceholderAPI отсутствует или ещё не загружен | Установите его для нужных подстановок; без PAPI hook возвращает исходный текст |
| `NoClassDefFoundError` из hook-класса | API optional-плагина отсутствует | Установите плагин, добавьте его API как `compileOnly` и проверяйте `Plugin.X.isEnabled()` после загрузки |
| `NoSuchMethodError` у Adventure | Байткод скомпилирован против другой JVM-сигнатуры API; её могла скрыто предоставить встроенная Adventure полного JAR прокси | Сверьте фактический compile classpath с Adventure целевого сервера, исключите встроенный Kyori из вспомогательного Velocity JAR и пересоберите затронутый плагин; простой перезапуск или замена build script прежний байткод не исправляют |
| Готовый компонент доходит через Velocity, а строковый шаблон пропадает | Backend принял пакет без обработчика `hlib:main` / `message` | Проверьте регистрацию обработчика на сервере игрока и согласованность версий протокола. Готовый `Component` доставляется через Adventure на прокси. |
| Сервер останавливается при старте HLib | Сервис обновлений недоступен на non-Windows | Проверьте DNS, HTTPS, proxy/firewall и `{{url_site_api}}/plugins` |
| После перехода на локальные каталоги или переноса контрактов возник `NoSuchMethodError`/`NoClassDefFoundError` | Потребитель собран против старого общего enum или прежнего пакета интерфейса | Импортируйте `PermissionNode`, `CooldownKey`, `MySQLTable` из `net.dehasher.hlib.api`, передавайте узел в конструктор команды и пересоберите потребитель |
| Команда создана, но не появилась | Constructor хранит объект, но не регистрирует его | Зарегистрируйте команду в `CommandMap`/`CommandManager` самостоятельно |
| SQL тормозит сервер | Query API синхронный | Выполняйте запрос через async scheduler и возвращайте Bukkit-операции в sync thread |
| Packet getter/setter падает после обновления | Изменилась структура Minecraft/PacketEvents | Сверьте PacketType, PacketEvents и его native wrapper, затем протестируйте на целевой версии |
| Первый YAML save падает | Provider ещё не инициализирован | Сначала вызовите `load()`; создавайте файл через `save()` только если он отсутствует, не затирайте существующий файл с ошибками |

## Ограничения, которые важно учитывать

- Folia region scheduler не используется.
- Общий Scheduler facade предоставляет только async-методы; Bukkit sync API находится в `Scheduler.Bukkit`.
- `Tools.isPerm` учитывает `Info.admins`: проверьте список `admins` в `info.yml`, так как он даёт обход части проверок прав.
- Ошибка Redis-подписки в `Performance.init()` вызывает остановку платформы; сбор статистики включайте осознанно.
- HLib содержит много глобального static state. Избегайте повторной инициализации и очищайте созданные вами задачи/подписки.
- `Requestor` корректно планирует срок практически только с `TimeUnit.SECONDS`.
- Config-массивы загружаются некорректно; используйте `List`.
- HTTP helpers, часть hook-методов и все DB query синхронны.
- `Plugin.isEnabled()` кэширует первый результат, поэтому ранняя проверка может навсегда сохранить `false`.
- Нативные wrappers PacketEvents зависят от версии протокола; HLib не содержит собственных packet wrappers.

## Публикация Wiki

Корневой README редактируется вручную. Страницы Wiki собираются из шаблонов `docs/wiki/`. При сборке `scripts/render-docs.py` подставляет в них свойства из `gradle.properties`. [Исходники Wiki](https://github.com/deHasher/HLib/tree/master/docs/wiki) · [Свойства проекта](https://github.com/deHasher/HLib/blob/master/gradle.properties)

```bash
python scripts/render-docs.py --check
python scripts/render-docs.py
```

Первая команда проверяет шаблоны, включая имена свойств, без записи файлов. Вторая сохраняет результат в `build/wiki/`. Для запуска достаточно стандартной библиотеки Python.

Workflow `docs` проверяет шаблоны в pull request. Публикация после изменений в `master` или ручного запуска из этой ветки записывает изменённые страницы в отдельный репозиторий Wiki. Правки управляемых страниц вносите в `docs/wiki/`, чтобы они сохранялись при следующей публикации. [Инструкция для участников](https://github.com/deHasher/HLib/blob/master/CONTRIBUTING.md)

## Диагностика перед issue

Соберите следующую информацию:

1. Версию HLib и ссылку на release.
2. Java runtime из `java -version`.
3. Точную версию Paper/Velocity и Minecraft.
4. Версии optional-плагинов, которых касается ошибка.
5. Полный stack trace без обрезки.
6. Минимальный код вызова HLib.
7. Результат `./gradlew clean build --stacktrace` для ошибки сборки.

Репозиторий: [github.com/deHasher/HLib](https://github.com/deHasher/HLib)

## Лицензия

Исходный код HLib распространяется по [GNU GPL-3.0](https://github.com/deHasher/HLib/blob/master/LICENSE).

### Канонические профили, созданные сайтом

Предшествующая проверка `HPlayer.createHPlayer` подтвердила чтение из SQL ID и сохранённого имени с профилем, добавленным после заполнения начального кэша, и внешней вставкой между SELECT и прежним INSERT IGNORE. Проверены ошибочный регистр первой попытки, последующий корректный вход, совпадение объекта кэша при параллельных запросах и создание одной строки профиля. Предыдущая реализация воспроизводимо не проходит проверку сохранения регистра имени сайта; исправленная проходит.

Изолированный SQL harness `build/verification` проверил 178 assertions с реальными HLib `HPlayer`, `MySQL` и Hikari. База - H2 в памяти в MariaDB mode, без внешнего сервера; адаптер заменяет `<=>` на `IS NOT DISTINCT FROM` и убирает column `CHARACTER SET ascii COLLATE ascii_bin`, таблица имён использует `VARCHAR_IGNORECASE`. Для проверки обработки гонки с сайтом duplicate при вставке аккаунта отображается из H2 `23505` в MariaDB `SQLState 23000 / error 1062`; это имитация метаданных ошибки драйвера. Это проверка поведения запросов, откатов и конкуренции, а не подтверждение MariaDB-совместимости. Лог - `results.txt`, воспроизведение дефекта до исправления - `regression-before.txt`, прежний отказ при регистрации одновременно с сайтом - `website-race-before.txt`, версии проверенных исходников - `source-hashes.json`.

24 октября 2026 года фабрика переведена на INSERT с no-op при дубликате и SELECT FOR UPDATE в одной транзакции; кеш публикуется после commit, одинаковая повторная загрузка идемпотентна. Изолированный стенд проверил 80 assertions на настоящих HPlayer и MySQL.transaction: внешние конкурентные вставки и rollback, canonical case, один объект при параллельном создании, ошибки SQL/commit без ложного кеша, конфликт ID/имени и post-commit публикацию identity без повторного SQL. База - H2 в памяти с адаптером dialect/advisory locks; сетевые подключения и plugin startup не выполняются. После успешной проверки тестовые исходники, fixtures и runner удалены по прямому указанию владельца; сохраняемой команды повторного запуска этого стенда больше нет. Полная offline-сборка с отключённым копированием артефакта прошла compilation, Shadow, Checkstyle и SpotBugs. Получен result/HLib.jar версии {{lib_version_plugin}}; копирование JAR и установка на сервер в этой проверке не выполнялись.

## Paper 1.21.11 и пакеты

Минимальный Paper - 1.21.11, единственный серверный descriptor - `paper-plugin.yml`. Собственные классы собираются с `--release {{java_version_target}}`; компиляция и анализаторы используют JDK {{java_version_build}}. Paperweight для HLib не требуется: прямых NMS-импортов нет. Пакеты предоставляет внешний PacketEvents {{dependency_version_packetevents}}, подключённый как `compileOnly` через CodeMC. HLib не вызывает его `load/init/terminate`: lifecycle принадлежит отдельному плагину.

При миграции удалены ProtocolLibHook и все 26 собственных packet wrappers. Публичное API намеренно изменено: используется PacketEventsHook и native PacketEvents types, потребители должны быть пересобраны. Предыдущие проверки ProtocolLib layouts и serializers больше не описывают текущую реализацию.

Убраны старые server-version ветки, reflection-обходы смены Bukkit enum/interface и InventoryView, устаревший `Class.newInstance()` конфигураций. `Translator` использует современный translation API, custom model data - компонент с float, головы - PlayerProfile. В `ItemsController.isInventoryFull` учтены nullable элементы storage contents, отмеченные современным Paper API.

### Java 25

Сборка, source/target, `--release`, Java toolchain и Checkstyle переведены на Java 25. CI уже читает `java_version_build` из gradle.properties и использует Temurin 25. Для загрузки HLib теперь нужна Java 25 как на Paper 1.21.11+, так и на Velocity; прежние результаты Java 21 выше относятся к предыдущему артефакту. `Tools.getDamager` и `Translator.resolveTranslationKey` используют pattern switch с прежним порядком выбора типа и обработкой null; неиспользуемые catch bindings в Translator и AttributeController заменены на `_`. Preview features не включены; публичные сигнатуры и строковые API не менялись.

Первичная проверка Java 25: compileJava, Checkstyle, SpotBugs и shadowJar завершились успешно; лог `build/java25-final.log`. В итоговом JAR 210 собственных классов имеют major 69 и minor 0, без preview bytecode. На `jbr-25.0.3/bin/java` повторены все 84 прежних assertions и добавлены 10 проверок ветвей pattern switch (null/Material в Translator, player/projectile/firework/TNT/cloud/null/unknown source в getDamager): всего 94 assertions. Packet fixture сохранил 15 успешных native encode/decode roundtrips. Логи этого прогона находились в `build/verification/paper-1.21.11/java25-packet-results.txt` и `java25-core-results.txt`; временный каталог позднее очищен. Эти 94 assertions относятся к предыдущему артефакту, а не к следующей завершающей проверке. Проверки старых packet wrappers относились к удалённой реализации и не переносятся на PacketEvents автоматически. Сервер, plugin startup, сеть и БД не запускались, JAR в plugins не копировался.

### Завершающая проверка Java 25 и Paper metadata

При предыдущей миграции синтаксиса проверены 126 разрешённых тогда Java-исходников HLib; прежний packet hook в эту проверку не входил и впоследствии заменён. В 26 файлах 78 неиспользуемых catch bindings и 6 lambda parameters заменены на `_`. JDK compiler AST больше не находит именованных неиспользуемых привязок. Кандидатов для `List.getFirst/removeFirst/getLast/removeLast` нет: `propertiesArray.get(0)` относится к Gson `JsonArray`, его API сохранён. Снимок и отчёты - `build/verification/java25-syntax`. При сверке отдельно сохранены параллельные изменения `EmoteCraftHook.textToString` и разделителя импортов `DateTimeFormatter`; преобразование EmoteCraft в pattern switch совпало с прежним результатом и типом исключения на 13 входах, включая null, строку, JSON и неизвестный тип.

Исправлены две ошибки загрузки общего API на Velocity без Bukkit. В `Translator.resolveTranslationKey` проверки null и String выполняются до pattern switch с Bukkit-типами: его bootstrap иначе разрешал `Material` ещё до выбора строковой ветки. В прежнем `Tools.headModify` локальная ссылка типа `ItemMeta` предотвращала разрешение иерархии Bukkit при верификации общего класса Tools; UUID, имя и texture сохранялись. Позднее метод удалён, настройка профилей перенесена в Bukkit-класс `ItemBuilder`. Проверки выполняли методы настоящего итогового JAR на classpath Velocity без Bukkit в обычном режиме JVM и с `-Xverify:all`; оба класса прошли оба режима. Proxy API подставлен без конструктора плагина, DNSController заменён локальной заглушкой.

В `org.gradle.jvmargs` удалён `-Djava.security.manager=allow`: Java 25 завершалась с кодом 1 ещё до запуска Gradle. Проверка `java -version` со всеми исходными параметрами воспроизвела отказ, с исправленными параметрами завершилась с кодом 0; отдельный пустой Gradle-проект с теми же параметрами также запустился успешно.

Сохранены семь точечных исключений для устаревших API: шесть обязательных методов `ConsoleCommandSender`/`Conversable` в `Console.java` и строковый `Player.sendTitle` в `Informer.java`. Предупреждения подавлены непосредственно на этих методах; сигнатуры и поведение не удалены и не заменены компонентами. Интерфейс консольного отправителя по-прежнему наследует Conversable, хотя conversation API отмечен для удаления. [ConsoleCommandSender](https://jd.papermc.io/paper/1.21.11/org/bukkit/command/ConsoleCommandSender.html), [Conversable](https://jd.papermc.io/paper/1.21.11/org/bukkit/conversations/Conversable.html).

Серверный `plugin.yml` удалён, используется только `paper-plugin.yml`; Velocity metadata сохранена. В Paper descriptor явно задан `join-classpath: true` для всех 21 необязательных зависимостей с `load: BEFORE`, включая прежде пропущенный Nexo. Проверка настоящим `PaperPluginMeta` сравнила сведения плагина и зависимости со старым дескриптором: 20 assertions прошли. В итоговом JAR есть `paper-plugin.yml` и `velocity-plugin.json`, `plugin.yml` отсутствует. Формат зависимостей описан в [Paper plugins](https://docs.papermc.io/paper/dev/getting-started/paper-plugins/).

Завершающая offline-сборка с компиляцией, Checkstyle, SpotBugs и упаковкой Shadow, без копирования артефакта на JDK 25 успешна, предупреждений javac нет; лог `build/java25-paper-final.log`. Отдельные 14 assertions проверили настоящий CraftMetaSkull и Paper profile с точными UUID/именем/textures, пустые значения, пропуск предмета без skull meta, передачу сообщений Console и её прежние no-op методы. Использованы vanilla registry bootstrap, подставной Server и ItemStack; MinecraftServer, plugin lifecycle, сеть и БД не запускались. JDK предупреждает о native access и Unsafe во внешних JLine/JOML, но проверки успешны. Исторические проверки удалённых packet wrappers не подтверждают поведение нового PacketEvents API. Артефакт не копировался в plugins.

## Переход на PacketEvents

11 ноября 2026 года packet API перенесён на отдельный PacketEvents {{dependency_version_packetevents}}. Удалены `ProtocolLibHook.java`, 26 файлов `wrapper/packet/bukkit`, локальный compile JAR `libs/ProtocolLib.jar` и старые build/descriptor dependencies. Добавлены `PacketEventsHook`, `Plugin.PACKET_EVENTS`, Maven compileOnly dependency и optional Paper dependency `packetevents` с `join-classpath: true`. Совместимые aliases старого API отсутствуют; потребителям нужна повторная сборка. Первичная миграция PacketEvents выполнена без изменения версии HLib 7.0.

На JDK 25 успешно выполнены `compileJava checkstyleMain spotbugsMain shadowJar` с отключённой задачей копирования артефакта. Checkstyle и SpotBugs завершились без замечаний; сохраняются два существовавших предупреждения deprecated UUID-overrides в `Console`. `result/HLib.jar` содержит 185 собственных классов Java 25 (major 69, minor 0), Paper/Velocity metadata, без `plugin.yml`, удалённых wrappers, ссылок на ProtocolLib и встроенной копии PacketEvents. Артефакт в `plugins` не копировался.

В отдельной JVM с `-Xverify:all` выполнены 4150 assertions на настоящем итоговом HLib и PacketEvents 2.14.0 при выбранном протоколе 1.21.11. Проверены body encode/decode spawn (id, UUID, position, pitch/yaw, type), metadata armor stand (невидимость, имя, gravity/flags), native equipment с PLAYER_HEAD, шесть GameEvent, все 4096 координат multi-block-change для отрицательной высоты, очередь remove/readd/limit/clear и снятие listeners только выбранного владельца. Реальный ProtocolManager 16 раз сериализовал общий spawn wrapper из двух потоков; каждый buffer корректно прочитан и освобождён, поле buffer wrapper сброшено. Это проверка сериализаторов, не настоящий канал Minecraft. Преобразование Bukkit ItemStack через SpigotReflectionUtil и настоящий CraftServer отдельно не проверялось.

Fixture использовал подставной Bukkit Server/Player, DNSController без сети, native Netty buffers/EmbeddedChannel и API PacketEvents без load/init/inject. Для classpath из производного Velocity удалены только service descriptors Kyori, требующие запущенный proxy. Отдельная JVM без Bukkit, PacketEvents и ProtocolLib успешно загрузила реальный HLib на Velocity и выполнила Tools.join, утилиты цветов и Plugin enum с `-Xverify:all`; ProxyServer подставной, constructor и lifecycle HLib не вызывались.

Нагрузочный сценарий, настоящий сервер/клиент, plugin startup, рабочие БД/Redis и updater не запускались. Временный стенд `build/verification/packetevents` удалён после общей проверки потребителей по указанию владельца; сохраняемого runner для этих assertions нет. Сборочные задачи выше воспроизводят компиляцию и анализаторы. `python scripts/render-docs.py --check` проверяет шаблоны Wiki.

### Каталог плагинов и обязательность PacketEvents

После уточнения владельца `Plugin` сохраняет обе константы `PACKET_EVENTS("packetevents")` и `PROTOCOL_LIB("ProtocolLib")`. ProtocolLib остаётся только записью каталога: удалённые hook, packet wrappers и compile dependency не восстановлены. HLib сохраняет `packetevents.required: false`; вызовы API выполняются без проверок наличия. В HLib таких проверок нет; сравнение имени в `PluginDisableEvent` отвечает за очистку listener/session state и не является проверкой доступности зависимости.

После восстановления enum-константы повторно успешно выполнены offline `compileJava checkstyleMain spotbugsMain shadowJar` с отключённой задачей копирования артефакта на JDK 25: семь задач, пять выполнены и две актуальны. Checkstyle и SpotBugs прошли; два прежних предупреждения `Console` сохранены. В новом `result/HLib.jar` проверены обе константы и optional Paper dependency, отсутствие ProtocolLib API references, hook и собственных packet wrappers. Строка `ProtocolLib` теперь ожидаемо присутствует в `Plugin.class` как имя элемента каталога. Исторические packet fixtures выше повторно не запускались. Копирование в `plugins` отключено; новый временный стенд не создавался.

## Ресурс hash для обновлений

В обеих точках входа HLib удалены Java-поле hash и его getter; прежние одинаковые значения перенесены без изменения в `src/main/resources/hash`. Новый публичный вызов - `Updater.run(String file)`. Проверка версии, адрес скачивания, валидация скачанного JAR, замена файла и остановка платформы вызывающим плагином сохраняют прежнее поведение.

На JDK 25 успешно выполнены offline `compileJava checkstyleMain spotbugsMain shadowJar` с отключённой задачей копирования артефакта: семь задач, шесть выполнены и одна актуальна. Checkstyle и SpotBugs прошли, два прежних deprecated UUID-overrides предупреждения `Console` сохранены. Итоговый `result/HLib.jar` содержит ровно один корневой `hash`, его bytes совпадают с исходными значениями обеих платформ, а в собственных class-файлах значение отсутствует. Оба platform entrypoints скомпилированы с новым API.

Reflection-only fixture с настоящим итоговым HLib.jar и `-Xverify:all` проверил 17 assertions: единственный `run(String)`, различение двух JAR, UTF-8 и внешние пробельные символы, отсутствующий/nested/directory/empty/blank ресурс, повреждённый ZIP, отсутствующий файл и каталог вместо JAR. Переименование и удаление JAR после чтения прошли на Windows, подтверждая закрытие файловых handles. Статически подтверждён порядок readHash → операции `.tmp` → URL скачивания; classloader lookup и извлечение файла отсутствуют.

Сам `Updater.run`, сетевые запросы, загрузка плагина и его updater lifecycle не запускались. Временный source fixture и синтетические JAR удалены; существующий `build/verification` не изменялся. Копирование в рабочий `plugins` отключено.

## Версия после миграций

После перехода на PacketEvents и переноса updater hash в ресурс версия HLib повышена с 7.0 до {{lib_version_plugin}}. Зависимости, Java/API и версия схемы `info.yml` не изменены. README и Wiki перегенерированы из шаблонов; `render-docs.py --check` пройден. Для самого инкремента сборка не запускалась: существующий `result/HLib.jar` сохранён без изменения. Приведённые выше результаты компиляции и isolated-проверок относятся к артефакту до этого повышения версии.

## Вложенные Map конфигураций

12 ноября 2026 года исправлена загрузка полей `Map` объектной модели в `ConfigurationUtils`: каждый уровень читает `getValues(false)` и рекурсивно преобразует дочерние sections в карты. Старый `getValues(true)` добавлял одновременно вложенные объекты и плоские пути их полей. Явный низкоуровневый API `getValues(true)`, обработка списков, `null`, точек в YAML-путях и публичные сигнатуры не менялись.

На настоящих `Configuration`, `StandaloneConfigurationProvider` и YAML выполнена одна и та же изолированная регрессионная проверка до и после исправления: 128 утверждений, 49 нарушений формы вложенных карт на прежней версии и ни одного на исправленном `result/HLib.jar`. Проверены три уровня вложенности, статические поля, вложенные Java-секции, `@Key`/`@Final`/`@Ignore`, скалярные и пустые карты, списки карт, порядок, прежнее поведение `null`/точек и три последовательных цикла загрузки/сохранения новым экземпляром модели. Подмен загрузчика и YAML не было. На окончательном JAR дополнительно пройдены 11 проверок неизменяемых leaf-карт и пользовательского serializer: `Map.of`, пустая карта, read-only вложенные map/list, загрузка и повторное сохранение. Скаляры не перезаписываются в исходной карте при преобразовании. Всего на финальном JAR - 139 проверок без ошибок. Стенд и отчёты находятся во временном каталоге `hlib-map-regression`.

Штатный `--offline build` с отключённой задачей копирования артефакта прошёл компиляцию Java 25, Checkstyle, SpotBugs и Shadow. Сохраняются два прежних deprecation-предупреждения `Console`; `test` сообщает `NO-SOURCE`, поэтому регрессионные утверждения выполнялись отдельной JVM. Проверка не устанавливает JAR в рабочий каталог плагинов, не запускает платформу, startup/update, БД или сетевые сценарии.

## Сетевые таймауты SQL

13 ноября 2026 года в HLib 7.9 добавлены defaults JDBC `connectTimeout=5000` и `socketTimeout=60000` только при отсутствии соответствующего параметра URL. Hikari `connectionTimeout` по-прежнему ограничивает выдачу connection из pool, а не SQL-операцию. Реальные парсеры MariaDB Connector/J 3.1.4 и MySQL Connector/J 8.0.31 подтвердили разные правила регистра имени параметра; дополнение URL учитывает их. Явные значения, включая `0`, не заменяются. Автоматических повторов запросов и транзакций нет. Контракт и ограничения описаны в [Databases](Databases).

На JDK 25 прошли `--offline compileJava checkstyleMain spotbugsMain`; Checkstyle и SpotBugs без замечаний, два прежних deprecated UUID-overrides предупреждения `Console` сохранены. `shadowJar` не запускался, готовый JAR и каталоги `plugins` не обновлялись.

В изолированной JVM с `-Xverify:all` пройдены 70 assertions на настоящем скомпилированном `MySQL` и обоих JDBC-драйверах: URL без query, пустой query, завершающий `&`, явный/нулевой timeout, повторяющиеся параметры, регистр, похожие имена, идемпотентное дополнение и пользовательская схема URL для выбранного MariaDB driver. Четыре локальных TCP-соединения к `127.0.0.1`, принимающему socket без ответа handshake, завершились с причиной `SocketTimeoutException`: явный timeout 250 ms сработал примерно за 268/358 ms, default 60000 ms - за 60018/60074 ms для MariaDB/MySQL. Standalone fixture находится во временном каталоге `hlib-sql-timeout-sfzi1jk1`.

Fixture проверяет чтение socket и преобразование настроек, а не настоящую MariaDB, восстановление заполненного Hikari pool или неопределённый commit. Вызовы SQL остаются синхронными; `Tools.getMySQL()` лишь читает ссылку и флаг `enabled`, без проверки связи. Plugin startup, игровые серверы, рабочие БД/Redis и внешние сетевые сервисы не запускались. Обновлены исходники Wiki и сгенерированный README для версии 7.9; `render-docs.py --check` пройден.