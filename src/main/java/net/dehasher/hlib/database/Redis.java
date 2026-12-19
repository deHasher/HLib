package net.dehasher.hlib.database;

import lombok.Getter;
import lombok.Setter;
import net.dehasher.hlib.Tools;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.JedisPubSub;
import redis.clients.jedis.RedisClient;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Getter
@Setter
public class Redis {
	private boolean isEnabled = true;
	private final RedisClient client;
	@Getter
	private static final Set<JedisPubSub> pubSubs = ConcurrentHashMap.newKeySet();

	public Redis(String address, String password) {
		String ip = address.split(":")[0];
		int port  = address.contains(":") ? Tools.parseInt(address.split(":")[1]) : 6379;

		DefaultJedisClientConfig config = DefaultJedisClientConfig.builder()
				.serverDefaultProtocol()
				.timeoutMillis(0)
				.password(password.isEmpty() ? null : password)
				.build();
		client = RedisClient.builder().hostAndPort(ip, port).clientConfig(config).build();
	}

	public void publish(String channel, String message) {
		try {
			getClient().publish(channel, message);
		} catch (Throwable _) {
			shutdown();
		}
	}

	public void shutdown() {
		setEnabled(false);
		getPubSubs().stream()
				.filter(JedisPubSub::isSubscribed)
				.forEach(JedisPubSub::unsubscribe);
		getClient().close();
	}

	public static class PubSub extends JedisPubSub {
		public PubSub() {
			Redis.getPubSubs().add(this);
		}
	}

	/* Пример создания канала обмена сообщениями и отправки в него сообщений:

			Scheduler.doAsync(() -> {
				Tools.getRedis().getClient().subscribe(new Redis.PubSub() {
					@Override
					public void onMessage(String channel, String message) {
						try {
							// Код...
						} catch (Throwable t) {
							// Важно отлавливать ошибки практически всегда!
							// Если что-то сломается то хера с два Jedis об этом сообщит правильно...
							Informer.send("Error!");
							t.printStackTrace();
						}
					}
				}, plugin.class.getSimpleName());
			});

			Tools.getRedis().publish(plugin.class.getSimpleName(), "i love your mom");

	// Пример вызова любой другой функции Redis'a:

			Tools.getRedis().getClient().zadd("top-players", 5, "test");

	*/
}