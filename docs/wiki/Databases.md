# MySQL, MariaDB и Redis

HLib включает HikariCP, MySQL Connector/J, MariaDB driver, Jedis и Commons Pool. Эти библиотеки уже находятся в `HLib.jar`, поэтому отдельное встраивание в ваш plugin JAR не требуется.

| Библиотека          | Версия в сборке                         |
|---------------------|-----------------------------------------|
| HikariCP            | `{{dependency_version_hikaricp}}`       |
| MySQL Connector/J   | `{{dependency_version_mysql}}`          |
| MariaDB Connector/J | `{{dependency_version_mariadb}}`        |
| Jedis               | `{{dependency_version_redis}}`          |
| Commons Pool        | `{{dependency_version_apache_commons}}` |

Все DB-вызовы HLib синхронные. Планирование вне main thread - ответственность вызывающего кода.

HLib сам не открывает SQL- или Redis-подключения. Их создаёт и настраивает использующий библиотеку плагин; для обычных утилит база данных не нужна.

## MySQL и MariaDB

[MariaDB Connector/J 4.0](https://mariadb.com/resources/blog/whats-new-in-mariadb-connector-j-4-0/) по умолчанию использует `sslMode=verify-full`. Серверу требуется TLS с проверяемым сертификатом. MariaDB Server 11.4+ поддерживает автоматическую проверку через обмен при аутентификации. Для более ранних серверов с собственным сертификатом задайте доверие к нему через `serverSslCert`. HLib сохраняет параметры JDBC URL и не отключает проверку TLS.

### Создание пула

```java
import net.dehasher.hlib.database.MySQL;

public final class Database {
	public static MySQL connect(String username, String password) {
		MySQL mysql = new MySQL(
			"127.0.0.1:3306", "minecraft", username, password,
			null, "mariadb", 300, 5, 1800, 10
		);
		if (!mysql.isEnabled()) {
			throw new IllegalStateException("Подключение к MariaDB не создано");
		}
		return mysql;
	}
}
```

Аргументы конструктора:

| Аргумент               | Значение                                              | Default при `null`/пустом значении |
|------------------------|-------------------------------------------------------|------------------------------------|
| `address`              | `host:port`                                           | обязателен                         |
| `database`             | имя базы                                              | обязателен                         |
| `username`, `password` | учётные данные                                        | передаются как есть                |
| `url`                  | JDBC template с `<driver>`, `<address>`, `<database>` | стандартный JDBC URL               |
| `driver`               | `mysql` или `mariadb`                                 | `mysql`                            |
| `keepaliveTime`        | секунды                                               | `300`                              |
| `connectionTimeout`    | секунды                                               | `5`                                |
| `maxLifetime`          | секунды                                               | `1800`                             |
| `poolSize`             | maximum pool size                                     | `10`                               |

Отсутствующие параметры JDBC URL дополняются `connectTimeout=5000` и `socketTimeout=60000` в миллисекундах для MySQL и MariaDB. Первый ограничивает подключение TCP, второй - ожидание данных из socket, включая ответ SQL и commit. Это отдельные настройки от `connectionTimeout` конструктора, который ограничивает только ожидание свободного connection в HikariCP. Socket timeout не задаёт общий deadline всей транзакции и не отменяет блокирующие callbacks вызывающего кода.

Явные параметры URL сохраняются, включая повторения и значение `0`, отключающее соответствующий timeout. Имена сопоставляются по правилам используемого драйвера: MariaDB без учёта регистра, MySQL с точным написанием `connectTimeout`/`socketTimeout`; исходный URL не переписывается. Для пользовательского URL без таймаутов действуют те же defaults. Запросы и транзакции автоматически не повторяются: при обрыве во время commit результат может быть неопределённым. Если требуются длительные операции, задайте подходящий `socketTimeout` явно; значение по умолчанию оставляет запас для поддерживаемого `GET_LOCK` до 30 секунд. Сетевые ограничения описаны в [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j/connection-parameters) и [MySQL Connector/J](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-networking.html).

Если компоненты HLib должны использовать этот пул, передайте его в `Tools.setMysqlInstance(mysql)`.

Это один глобальный пул HLib. Не заменяйте чужое подключение, если нескольким плагинам нужен общий доступ. Для собственных таблиц можно хранить `MySQL` локально и вообще не регистрировать его в `Tools`.

## Prepared query

```java
import net.dehasher.hlib.Color;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.Scheduler;
import net.dehasher.hlib.database.MySQL;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import java.util.concurrent.atomic.AtomicReference;

public record PlayerLookup(MySQL mysql) {
	public void sendName(Player player, int playerId) {
		Scheduler.doAsync(() -> {
			AtomicReference<String> name = new AtomicReference<>("Игрок не найден");
			boolean success = mysql.query("SELECT name FROM players WHERE id = ?")
				.setArgs(playerId)
				.setResult(resultSet -> {
					if (resultSet.next()) name.set(resultSet.getString("name"));
				})
				.execute();

			String result = success ? name.get() : "Ошибка запроса";
			Scheduler.Bukkit.doSync(() -> Informer.send(player,
				Color.component("<gray>Результат: <white><result>", Placeholder.unparsed("result", String.valueOf(result)))));
		});
	}
}
```

Callback `setResult` выполняется в том же потоке, что и запрос, пока `ResultSet` открыт. Не сохраняйте `ResultSet` для последующего использования.

## INSERT и generated key

```java
import net.dehasher.hlib.database.MySQL;
import java.util.Optional;

public record Players(MySQL mysql) {
	public Optional<Integer> insert(String name) {
		return mysql.query("INSERT INTO players (name) VALUES (?)")
			.setArgs(name)
			.executeInsert();
	}
}
```

Пустой `Optional` означает либо отсутствие generated key, либо ошибку. Эти состояния API не различает.

## Batch

`MySQL.Query.executeBatch()` выполняется без явной транзакции. Пустой массив означает и пустой batch, и ошибку. Для атомарной записи используйте `MySQL.Transaction.batch`. В примере оба метода добавляют одинаковые теги. Выберите один из них.

```java
import net.dehasher.hlib.database.MySQL;
import java.sql.SQLException;
import java.util.List;

public record PlayerTags(MySQL mysql) {
	private static final String INSERT = "INSERT INTO player_tags (player_id, tag) VALUES (?, ?)";

	public int[] add() {
		return mysql.query(INSERT)
			.addBatch(10, "builder")
			.addBatch(11, "admin")
			.executeBatch();
	}

	public int[] addAtomically() throws SQLException {
		List<Object[]> rows = List.of(
			new Object[]{10, "builder"},
			new Object[]{11, "admin"}
		);
		return mysql.transaction(transaction -> transaction.batch(INSERT, rows));
	}
}
```

`Transaction.batch` использует соединение текущей транзакции. Один подготовленный запрос получает по набору аргументов из каждого `Object[]` в порядке списка. Перед вызовом `executeBatch()` проверяются наличие каждого массива и точное количество параметров. Внутри массива допустимы значения `null` для SQL NULL. Пустой список возвращает пустой `int[]` без подготовки запроса.

Для каждой строки возвращается количество изменённых записей либо `Statement.SUCCESS_NO_INFO`, когда драйвер подтверждает выполнение без точного числа. Код `Statement.EXECUTE_FAILED`, неполный результат и ошибки JDBC приводят к `SQLException`. Передайте исключение из callback наружу для отката всей транзакции.

## Транзакции

Для атомарного изменения нескольких записей используйте `MySQL.transaction(...)`. Callback получает один `MySQL.Transaction`, связанный с одним JDBC connection и текущим потоком:

```java
import net.dehasher.hlib.database.MySQL;
import java.sql.SQLException;

public record Purchases(MySQL mysql) {
	public long buy(String name, long price) throws SQLException {
		if (price <= 0) throw new IllegalArgumentException("Цена должна быть положительной");
		return mysql.transaction(transaction -> {
			int changed = transaction.update(
				"UPDATE wallets SET balance = balance - ? WHERE name = ? AND balance >= ?",
				price, name, price
			);
			if (changed != 1) throw new SQLException("Недостаточный баланс или неизвестный игрок");
			return transaction.insert("INSERT INTO purchases (name, price) VALUES (?, ?)", name, price);
		});
	}
}
```

| Метод                                     | Результат                                                                       |
|-------------------------------------------|---------------------------------------------------------------------------------|
| `transaction.update(sql, args...)`        | Количество изменённых строк как `int`                                           |
| `transaction.batch(sql, rows)`            | Массив JDBC-результатов `int[]` в порядке строк                                 |
| `transaction.insert(sql, args...)`        | Generated key как `long`; требует ровно одну вставленную строку и непустой ключ |
| `transaction.query(sql, reader, args...)` | Значение, возвращённое `reader.apply(ResultSet)`                                |
| `mysql.transaction(action)`               | Значение callback после успешного commit                                        |

Оба callback используют `MySQL.ThrowingFunction<T, R>` и могут выбрасывать `SQLException`. `ResultSet` открыт только во время `reader`; сохраняйте извлечённые значения, а не JDBC-объекты. При выходе из основного callback транзакция закрывается для последующих вызовов, даже если её объект был сохранён. Использование из другого потока запрещено.

При нормальном возврате callback выполняется commit. `SQLException`, `RuntimeException` и `Error` приводят к попытке rollback и передаются вызывающему коду. Ошибка rollback добавляется к исходной как suppressed; statements, result sets и connection закрываются автоматически. Автоматических повторов нет. Ошибка связи во время commit может означать неопределённый результат на стороне сервера: не повторяйте денежную операцию вслепую.

Все вызовы остаются синхронными; выполняйте их через async `Scheduler`. Не вызывайте команды Bukkit, внешние HTTP API или выдачу предметов внутри callback: SQL rollback не отменяет эти действия. Транзакции гарантируют атомарность только для transactional таблиц (например, InnoDB); DDL и другие команды с неявным commit в callback не допускаются. Вложенный `mysql.query(...)` открывает отдельное соединение и не входит в текущую транзакцию - используйте только переданный объект `Transaction`.

Новое API не подавляет и не логирует SQL-ошибки: обработка и безопасное сообщение об ошибке остаются ответственностью вызывающего кода. Старый builder `MySQL.Query` сохраняет прежнее поведение.

## Транзакция под именованной блокировкой

HLib `{{lib_version_plugin}}` добавляет `mysql.lockedTransaction(lockName, timeoutSeconds, callback)`. API получает MySQL/MariaDB `GET_LOCK` на том же выделенном connection **до** callback и освобождает `RELEASE_LOCK` во внешнем finally **после** commit либо rollback. Это подходит для общей квоты, которую одновременно применяют несколько сервисов.

```java
import net.dehasher.hlib.database.MySQL;
import java.sql.SQLException;
import java.sql.Timestamp;

public record Registrations(MySQL mysql) {
	public void register(Timestamp since, Timestamp now, long maximum) throws SQLException {
		mysql.lockedTransaction("example:registration", 5, transaction -> {
			long count = transaction.query("SELECT COUNT(*) FROM registration_event WHERE registered_at >= ?", result -> {
				if (!result.next()) throw new SQLException("Не удалось получить число регистраций");
				return result.getLong(1);
			}, since);
			if (count >= maximum) throw new SQLException("Квота регистраций исчерпана");
			transaction.update("INSERT INTO registration_event (registered_at) VALUES (?)", now);
			return null;
		});
	}
}
```

Имя допускает 1–64 символа `a-z A-Z 0-9 : _ -`, ожидание - 0–30 секунд. Timeout либо ошибка получения lock не запускает callback. Ошибка освобождения закрывает физическое соединение через `abort`, чтобы блокировка не осталась в пуле. Первичная ошибка сохраняется; ошибки rollback/release/abort/close добавляются как suppressed. Нельзя вручную освобождать lock или выполнять COMMIT внутри callback. Обычный `transaction` сохраняет прежнюю семантику. HTTP-политику и другие внешние чтения готовьте до захвата блокировки, а актуальные SQL-счётчики читайте внутри неё.

## Своя DDL-константа

```java
import net.dehasher.hlib.api.MySQLTable;

public enum Tables implements MySQLTable {
	PLAYER_TAGS("CREATE TABLE IF NOT EXISTS player_tags (player_id INT NOT NULL, tag VARCHAR(64) NOT NULL)");

	private final String value;

	Tables(String value) {
		this.value = value;
	}

	@Override
	public String getValue() {
		return value;
	}
}
```

Для создания таблицы вызовите `mysql.query(Tables.PLAYER_TAGS).setQuiet(false).execute()`. Перегрузка `query(MySQLTable)` включает quiet-режим автоматически. `setQuiet(false)` нужен, чтобы ошибка DDL была видна в логе и `execute()` вернул `false`.

## SQL-модели HLib

После регистрации глобального пула инициализируйте таблицы нужных моделей. Для профилей игроков вызовите `Scheduler.doAsync(HPlayer::initMySQL)`, для задержек - `Cooldowner.initMySQL()`.

Локальные типы задержки реализуют `CooldownKey`. Для `isStrict() == true` сохраняется общий формат `cooldown_id` из имени объекта и `type.name()`, а `server_id` ограничивает загрузку текущим сервером. Класс enum в SQL-ключ не входит; перенос типа в каталог плагина с прежним именем не требует изменения таблицы.

`HPlayer.initMySQL()` синхронно создаёт и загружает `hlib_player`; поэтому в примере он запускается вне main thread. `Cooldowner.initMySQL()` сам планирует асинхронную загрузку `hlib_cooldown`. Не используйте эти подсистемы до завершения их загрузки; единого callback готовности нет.

`HPlayer.createHPlayer(name)` возвращает известный профиль из кэша; при промахе выполняет INSERT имени с no-op при дубликате и SELECT id/name FOR UPDATE в одной SQL-транзакции. Профиль, созданный сайтом или другим потоком, использует реальный ID и сохранённый регистр имени; незавершённая внешняя вставка сначала должна commit/rollback. Объект публикуется в кэше только после успешного commit. Ошибка SQL сохраняет исходную причину в IllegalStateException и не добавляет ложный профиль. `getHPlayer(name)` и `getHPlayer(id)` остаются cache-only и могут вернуть null.

Создание и публикация синхронизированы общим закрытым lock; одинаковая пара ID/имя при повторной загрузке принимается идемпотентно, фабрики возвращают уже известный объект. Public-конструктор также синхронизирует обе карты и может публиковать уже подтверждённую транзакцией пару без нового SQL. Конфликт ID с другим именем или имени с другим ID отклоняется без подмены кэша. Это не API переименования: уже закэшированный профиль автоматически не перечитывается при внешнем SQL rename/delete. HLib не регистрирует обработчики входа игроков для заполнения модели - это делает использующий её плагин. Все операции SQL синхронны; вызывающий код обязан использовать рабочий поток и не запускать parent INSERT отдельно от зависимых записей.

## Ограничения MySQL API

- `MySQL.Query` изменяемый и не должен использоваться одновременно из нескольких потоков.
- SELECT требует `setResult`; иначе HLib вызывает `executeUpdate`.
- Query с `setResult` всегда использует `executeQuery`, даже если SQL является UPDATE.
- `query(sql, true).execute()` возвращает `true` и при `SQLException`; quiet-режим не подходит для контроля успеха.
- `MySQL.Query.executeBatch()` не открывает явную транзакцию. Для атомарной пакетной записи используйте `Transaction.batch`.
- Аргументы SQL-ошибки выводятся в лог. Не передавайте секреты как параметры запросов, если их нельзя логировать.
- `setEnabled(true)` не восстанавливает уже закрытый pool.
- Вызывайте `mysql.shutdown()` при остановке владельца подключения.

## Redis

### Подключение и проверка

```java
import net.dehasher.hlib.Tools;
import net.dehasher.hlib.database.Redis;

public final class RedisConnection {
	public static Redis connect(String password) {
		Redis redis = new Redis("127.0.0.1:6379", password);
		try {
			String response = redis.getClient().ping();
			if (response == null || !response.equals("PONG")) throw new IllegalStateException("Redis не ответил PONG");
			Tools.setRedisInstance(redis);
			return redis;
		} catch (RuntimeException exception) {
			redis.shutdown();
			throw exception;
		}
	}
}
```

В версии 10.0 вместо `getPool()` и `getPoolDefault()` используйте `getClient()` и пересоберите потребителей. Это один экземпляр `RedisClient` на объект `Redis`. Клиент сам берёт соединение из пула и возвращает его после команды. Его нельзя закрывать через try-with-resources на каждую операцию. За закрытие отвечает `Redis.shutdown()`.

Jedis может открыть соединение при создании клиента, чтобы определить протокол. Для явной проверки доступности выполните `PING`. Таймауты соединения и чтения по-прежнему равны нулю, пустой пароль отключает аутентификацию. IPv6-адреса текущий разбор адреса не поддерживает. Для ключей с TTL используйте `redis.getClient().set(key, value, SetParams.setParams().ex(seconds))`.

### Publish

Для отправки сообщения вне основного потока вызовите `Scheduler.doAsync(() -> redis.publish("example:updates", "reload"))`.

При ошибке `publish` подавляет исключение и закрывает Redis. Вызывающий код не получает результат публикации.

### Subscribe

`RedisClient.subscribe` занимает одно соединение из пула и блокирует поток до отписки. Выделите для подписки отдельный поток. В примере владелец Redis запускает подписку через `UpdateSubscriber.start(redis)` и сохраняет возвращённый `ExecutorService`.

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.database.Redis;
import net.kyori.adventure.text.Component;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class UpdateSubscriber {
	public static ExecutorService start(Redis redis) {
		ExecutorService executor = Executors.newSingleThreadExecutor();
		executor.execute(() -> redis.getClient().subscribe(new Redis.PubSub() {
			@Override
			public void onMessage(String channel, String message) {
				Informer.send(Component.text(channel + ": " + message));
			}
		}, "example:updates"));
		return executor;
	}
}
```

При остановке плагина сначала вызовите `redis.shutdown()` для отписки и закрытия клиента, затем `executor.shutdown()`.

Все `Redis.PubSub` хранятся в одном глобальном set и не удаляются автоматически. Shutdown одного Redis вызывает unsubscribe для активных subscribers всех экземпляров; предпочтительно иметь один общий Redis instance.

На Bukkit HLib закрывает зарегистрированные глобальные SQL/Redis-пулы при собственном отключении. На Velocity такого закрытия в entrypoint нет; владелец подключений должен закрывать их сам. Отдельные, не зарегистрированные в `Tools` экземпляры всегда закрывает их владелец.