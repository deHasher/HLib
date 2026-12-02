package net.dehasher.hlib.config;

import com.google.common.collect.Lists;
import net.dehasher.hlib.data.Platform;
import net.dehasher.hlib.file.Configuration;
import net.dehasher.hlib.file.Annotations.Final;
import net.dehasher.hlib.file.Annotations.Key;
import net.dehasher.hlib.file.Annotations.Comment;
import net.dehasher.hlib.file.ConfigurationSection;
import java.util.List;

public class Info extends Configuration {
	@Comment("Версия конфигурации, не изменять.")
	@Key("version")
	@Final
	public static String version = "${lib_version_info}";

	@Comment({
			"",
			"Имя консоли.",
			"Если менять - то сразу на всех серверах.",
	})
	@Key("console-name")
	public static String consoleName = "Консоль";

	@Comment({
			"",
			"Название сервера и его идентификатор.",
	})
	@Key("server")
	public Server server = new Server();
	public static class Server implements ConfigurationSection {
		@Key("id")
		public static int id = 1;
		@Key("name")
		public static String name = Platform.get() == Platform.BUKKIT ? "survival" : "proxy";
	}

	@Comment({
			"",
			"Кастомные заполнители формата <prefix> и <site_url>.",
			"Доступны везде.",
	})
	@Key("placeholders")
	public Placeholders placeholders = new Placeholders();
	public static class Placeholders implements ConfigurationSection {
		@Key("enabled")
		public static boolean enabled = true;

		@Key("prefix")
		public static String prefix = "<blue>HLib <gray>> <white>";

		@Key("site_url")
		public static String site_url = "${author_lower}.net";
	}

	@Comment({
			"",
			"Администрация у которой будет полный доступ.",
			"Возможности:",
			"Доступ ко всем возможностям этого плагина и других плагинов, которые используют этот плагин.",
			"Возможность писать команды через # от имени консоли. Пример: #gm 1 ${author}",
	})
	@Key("admins")
	public static List<String> admins = Lists.newArrayList(List.of("${author}", "${author_twink}"));

	@Comment({
			"",
			"Фейковый онлайн сервера.",
			"Если значение 400% и текущий онлайн 5 игроков, то будет отображаться",
			"онлайн 25 игроков через кастомный заполнитель.",
			"",
			"need-randomize - Прибавляет случайным образом к онлайну от 1 до 9 игроков.",
	})
	@Key("fake-online")
	public FakeOnline fakeOnline = new FakeOnline();
	public static class FakeOnline implements ConfigurationSection {
		@Key("need-randomize")
		public static boolean needRandomize = true;
		@Key("percent")
		public static String percent = "50%";
	}

	@Comment({
			"",
			"Заголовки запросов в формате JSON.",
			"Используется в основном для авторизации по API.",
			"Задавать сюда настройки следует только если они были предоставлены лично ${author}'ом.",
			"Ключ JSON - полный URL запроса, значение - объект со строковыми заголовками.",
			"URL должен точно совпадать с адресом запроса после замены заполнителей.",
			"Заголовки, переданные в Informer явно, имеют приоритет.",
			"Пример: {\"https://example.com/api\":{\"Authorization\":\"Bearer EXAMPLE_KEY\",\"X-Client\":\"example\"}}",
	})
	@Key("headers")
	public static String headers = "";

	@Comment({
			"",
			"Общая база GeoLite2 City."
	})
	@Key("geoip")
	public GeoIP geoIP = new GeoIP();
	public static class GeoIP implements ConfigurationSection {
		@Comment("Прямая HTTPS-ссылка на файл .mmdb без ключа лицензии; обновляется при каждом запуске.")
		@Key("download-url")
		public static String downloadUrl = "${url_site}/libs/files/GeoLite2-City.mmdb";
		@Comment("Язык названий; при отсутствии перевода используется английский.")
		@Key("locale")
		public static String locale = "ru";
	}

	@Comment({
			"",
			"Прокси Telegram."
	})
	@Key("telegram-proxy")
	public TelegramProxy telegramProxy = new TelegramProxy();
	public static class TelegramProxy implements ConfigurationSection {
		@Comment("NO_PROXY, HTTP, SOCKS4 или SOCKS5. HTTP поддерживает авторизацию без параметров JVM.")
		@Key("type")
		public static String type = "NO_PROXY";
		@Comment("Адрес и порт прокси.")
		@Key("host")
		public static String host = "";
		@Key("port")
		public static int port = 12345;
		@Comment("Пустое имя отключает авторизацию. SOCKS4 использует только имя.")
		@Key("username")
		public static String username = "";
		@Key("password")
		public static String password = "";
	}

	@Comment({
			"",
			"Отправка callback уведомлений о событиях на API.",
			"Заполнитель <name> заменяется на server.name.",
			"Заполнитель <id> заменяется на server.id.",
			"POST[\"msg\"] - Тело сообщения.",
			"POST[\"type\"] - Тип события.",
			"",
			"Чтобы отключить уведомления - ничего не указывайте в сообщении.",
	})
	@Key("api-notifications")
	public ApiNotifications apiNotifications = new ApiNotifications();
	public static class ApiNotifications implements ConfigurationSection {
		@Comment({
				"",
				"Ссылка на сервер-обработчик.",
		})
		@Key("url")
		public static String url = "${url_site_api}/alert";

		@Key("messages")
		public Messages messages = new Messages();
		public static class Messages implements ConfigurationSection {
			@Comment({
					"",
					"Включение сервера.",
			})
			@Key("on-enable")
			public static String onEnable = "Сервер <name> #<id> запущен.";

			@Comment({
					"",
					"Выключение сервера.",
			})
			@Key("on-disable")
			public static String onDisable = "Сервер <name> #<id> остановлен.";

			@Comment({
					"",
					"Ошибка в консоли.",
			})
			@Key("on-thrown")
			public static String onThrown = "Ошибка на сервере <name> #<id>:```<error>```";

			@Comment({
					"",
					"Получение игроком запрещённого права.",
					"Если игрок получил /op [ник], то запрещённое право будет: 'minecraft.op'.",
			})
			@Key("on-dangerous-permissions")
			public static String onDangerousPermissions = "Игрок <player> попытался получить опасное право <permission> на сервере <name> #<id> и был заблокирован!";

			@Comment({
					"",
					"Если был включён вайтлист при включении сервера.",
			})
			@Key("is-whitelist-enabled")
			public static String isWhitelistEnabled = "Сервер <name> #<id> находится на тех. работах.";

			@Comment({
					"",
					"Если был включён вайтлист при включении сервера.",
			})
			@Key("on-punishment")
			public OnPunishment onPunishment = new OnPunishment();
			public static class OnPunishment implements ConfigurationSection {
				@Key("ban")
				public Ban ban = new Ban();
				public static class Ban implements ConfigurationSection {
					@Key("icon")
					public Icon icon = new Icon();
					public static class Icon implements ConfigurationSection {
						@Key("added")
						public static String added = "⛔";
						@Key("removed")
						public static String removed = "✅";
					}
					@Key("type")
					public Type type = new Type();
					public static class Type implements ConfigurationSection {
						@Key("added")
						public static String added = "бан";
						@Key("removed")
						public static String removed = "разбан";
					}
				}
				@Key("mute")
				public Mute mute = new Mute();
				public static class Mute implements ConfigurationSection {
					@Key("icon")
					public Icon icon = new Icon();
					public static class Icon implements ConfigurationSection {
						@Key("added")
						public static String added = "🔇";
						@Key("removed")
						public static String removed = "✅";
					}
					@Key("type")
					public Type type = new Type();
					public static class Type implements ConfigurationSection {
						@Key("added")
						public static String added = "мут";
						@Key("removed")
						public static String removed = "размут";
					}
				}
				@Key("warn")
				public Warn warn = new Warn();
				public static class Warn implements ConfigurationSection {
					@Key("icon")
					public Icon icon = new Icon();
					public static class Icon implements ConfigurationSection {
						@Key("added")
						public static String added = "⚠️";
						@Key("removed")
						public static String removed = "✅";
					}
					@Key("type")
					public Type type = new Type();
					public static class Type implements ConfigurationSection {
						@Key("added")
						public static String added = "предупреждение";
						@Key("removed")
						public static String removed = "снятие предупреждения";
					}
				}
				@Key("header")
				public Header header = new Header();
				public static class Header implements ConfigurationSection {
					@Key("added")
					public static String added = "Новое наказание (<type>)";
					@Key("removed")
					public static String removed = "Наказание снято (<type>)";
				}
				@Key("date")
				public Date date = new Date();
				public static class Date implements ConfigurationSection {
					@Key("start")
					public static String start = "Дата выдачи";
					@Key("end")
					public End end = new End();
					public static class End implements ConfigurationSection {
						@Key("added")
						public static String added = "Дата окончания";
						@Key("removed")
						public static String removed = "Окончание было";
					}
				}
				@Key("who-was-punished")
				public static String whoWasPunished = "Игрок";
				@Key("who-punished")
				public static String whoPunished = "Выдал";
				@Key("who-unpunished")
				public static String whoUnpunished = "Снял";
				@Key("who-old-punished")
				public static String whoOldPunished = "Выдал ранее";
				@Key("server")
				public static String server = "Сервер";
				@Key("duration")
				public static String duration = "Срок истечения";
				@Key("reason")
				public static String reason = "Причина";
				@Key("removal-reason")
				public static String removalReason = "Причина снятия";
				@Key("unknown")
				public static String unknown = "Неизвестно";
				@Key("forever")
				public static String forever = "Навсегда";
				@Key("never")
				public static String never = "Никогда";
				@Key("yes")
				public static String yes = "Да";
				@Key("is-ip-punishment")
				public static String isIpPunishment = "По айпи";
				@Key("is-silent-punishment")
				public static String isSilentPunishment = "Скрытно";
				@Key("border")
				public static String border = "━━━━━━━━━━━━━━━━━━━━";
			}
		}
	}

	@Comment({
			"",
			"Суффиксы сокращения чисел.",
	})
	@Key("short-numbers-suffixes")
	public static List<String> shortNumbersSuffixes = Lists.newArrayList(List.of(
			"",
			" тыс-1000",
			" млн-1000000",
			" млрд-1000000000",
			" трлн-1000000000000",
			" квдрлн-1000000000000000"
	));

	@Comment({
			"",
			"Форматы времени в винительном падеже.",
			"Названия дней недели в именительном падеже.",
			"Названия месяцев в именительном и родительном падежах.",
			"Форматы наречий само собой не измеряются по падежам.",
	})
	@Key("date-time")
	public DateTime dateTime = new DateTime();
	public static class DateTime implements ConfigurationSection {
		@Key("before-yesterday")
		public static String beforeYesterday = "Позавчера";
		@Key("yesterday")
		public static String yesterday = "Вчера";
		@Key("today")
		public static String today = "Сегодня";
		@Key("tomorrow")
		public static String tomorrow = "Завтра";
		@Key("after-tomorrow")
		public static String afterTomorrow = "Послезавтра";
		@Key("january-1")
		public static String january1 = "январь";
		@Key("january-2")
		public static String january2 = "января";
		@Key("february-1")
		public static String february1 = "февраль";
		@Key("february-2")
		public static String february2 = "февраля";
		@Key("march-1")
		public static String march1 = "март";
		@Key("march-2")
		public static String march2 = "марта";
		@Key("april-1")
		public static String april1 = "апрель";
		@Key("april-2")
		public static String april2 = "апреля";
		@Key("may-1")
		public static String may1 = "май";
		@Key("may-2")
		public static String may2 = "мая";
		@Key("june-1")
		public static String june1 = "июнь";
		@Key("june-2")
		public static String june2 = "июня";
		@Key("july-1")
		public static String july1 = "июль";
		@Key("july-2")
		public static String july2 = "июля";
		@Key("august-1")
		public static String august1 = "август";
		@Key("august-2")
		public static String august2 = "августа";
		@Key("september-1")
		public static String september1 = "сентябрь";
		@Key("september-2")
		public static String september2 = "сентября";
		@Key("october-1")
		public static String october1 = "октябрь";
		@Key("october-2")
		public static String october2 = "октября";
		@Key("november-1")
		public static String november1 = "ноябрь";
		@Key("november-2")
		public static String november2 = "ноября";
		@Key("december-1")
		public static String december1 = "декабрь";
		@Key("december-2")
		public static String december2 = "декабря";
		@Key("monday")
		public static String monday = "понедельник";
		@Key("tuesday")
		public static String tuesday = "вторник";
		@Key("wednesday")
		public static String wednesday = "среда";
		@Key("thursday")
		public static String thursday = "четверг";
		@Key("friday")
		public static String friday = "пятница";
		@Key("saturday")
		public static String saturday = "суббота";
		@Key("sunday")
		public static String sunday = "воскресенье";
		@Key("year")
		public static String year = " год";
		@Key("years-1")
		public static String years1 = " года";
		@Key("years-2")
		public static String years2 = " лет";
		@Key("month")
		public static String month = " месяц";
		@Key("months-1")
		public static String months1 = " месяца";
		@Key("months-2")
		public static String months2 = " месяцев";
		@Key("week")
		public static String week = " неделю";
		@Key("weeks-1")
		public static String weeks1 = " недели";
		@Key("weeks-2")
		public static String weeks2 = " недель";
		@Key("day")
		public static String day = " день";
		@Key("days-1")
		public static String days1 = " дня";
		@Key("days-2")
		public static String days2 = " дней";
		@Key("hour")
		public static String hour = " час";
		@Key("hours-1")
		public static String hours1 = " часа";
		@Key("hours-2")
		public static String hours2 = " часов";
		@Key("minute")
		public static String minute = " минуту";
		@Key("minutes-1")
		public static String minutes1 = " минуты";
		@Key("minutes-2")
		public static String minutes2 = " минут";
		@Key("second")
		public static String second = " секунду";
		@Key("seconds-1")
		public static String seconds1 = " секунды";
		@Key("seconds-2")
		public static String seconds2 = " секунд";
		@Key("separator")
		public static String separator = ", ";
		@Key("undefined")
		public static String undefined = "-";
	}
}