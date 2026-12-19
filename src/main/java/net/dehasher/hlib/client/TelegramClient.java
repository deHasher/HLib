package net.dehasher.hlib.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.config.Info;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.apache.hc.core5.util.TimeValue;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Getter(AccessLevel.PRIVATE)
public final class TelegramClient implements AutoCloseable {

	@Getter(AccessLevel.PRIVATE)
	private static final Gson gson = new Gson();
	private final String baseUrl;
	private final Object lock = new Object();
	private final Set<HttpPost> requests = ConcurrentHashMap.newKeySet();
	private final CloseableHttpClient client;
	private final ScheduledThreadPoolExecutor deadlines;
	@Setter(AccessLevel.PRIVATE)
	private boolean closed;

	public TelegramClient(String token) {
		if (token == null || !token.matches("[A-Za-z0-9_:-]+")) throw new IllegalArgumentException("Некорректный токен Telegram.");
		this.baseUrl = "${url_tg_api}/bot" + token + "/";
		String type = Info.TelegramProxy.type.toUpperCase();
		if (!Set.of("NO_PROXY", "HTTP", "SOCKS4", "SOCKS5").contains(type)) throw new IllegalArgumentException("Неизвестный тип прокси Telegram.");
		PoolingHttpClientConnectionManagerBuilder manager = PoolingHttpClientConnectionManagerBuilder.create()
				.setMaxConnTotal(4)
				.setMaxConnPerRoute(4)
				.setDefaultConnectionConfig(ConnectionConfig.custom()
						.setConnectTimeout(Timeout.ofSeconds(10))
						.setSocketTimeout(Timeout.ofSeconds(30))
						.setValidateAfterInactivity(TimeValue.ofSeconds(1))
						.build());
		if (type.startsWith("SOCKS")) {
			InetSocketAddress proxy = new InetSocketAddress(Info.TelegramProxy.host, Info.TelegramProxy.port);
			String username = Info.TelegramProxy.username;
			String password = Info.TelegramProxy.password;
			manager.setDnsResolver(new DnsResolver() {
				@Override
				public InetAddress[] resolve(String host) {
					return null;
				}

				@Override
				public String resolveCanonicalHostname(String host) {
					return host;
				}
			});
			manager.setDetachedSocketFactory(_ -> new SocksSocket(type, proxy, username, password));
		}
		HttpClientBuilder builder = HttpClientBuilder.create()
				.setConnectionManager(manager.build())
				.setDefaultRequestConfig(RequestConfig.custom()
						.setConnectionRequestTimeout(Timeout.ofSeconds(10))
						.setResponseTimeout(Timeout.ofSeconds(30))
						.setRedirectsEnabled(false)
						.build())
				.disableAutomaticRetries()
				.disableRedirectHandling()
				.disableCookieManagement();
		if (type.equals("HTTP")) {
			builder.setProxy(new HttpHost(Info.TelegramProxy.host, Info.TelegramProxy.port));
			if (!Info.TelegramProxy.username.isEmpty()) {
				BasicCredentialsProvider credentials = new BasicCredentialsProvider();
				credentials.setCredentials(new AuthScope(Info.TelegramProxy.host, Info.TelegramProxy.port),
						new UsernamePasswordCredentials(Info.TelegramProxy.username, Info.TelegramProxy.password.toCharArray()));
				builder.setDefaultCredentialsProvider(credentials);
			}
		}
		this.client = builder.build();
		this.deadlines = new ScheduledThreadPoolExecutor(1, task -> {
			Thread thread = new Thread(task, "HLib Telegram Deadline");
			thread.setDaemon(true);
			return thread;
		});
		getDeadlines().setRemoveOnCancelPolicy(true);
	}

	public JsonObject execute(String method, JsonObject payload) throws IOException {
		if (method == null || !method.matches("[A-Za-z][A-Za-z0-9]*")) throw new IllegalArgumentException("Некорректный метод Telegram.");
		HttpPost request = new HttpPost(getBaseUrl() + method);
		request.setEntity(new StringEntity(getGson().toJson(payload), ContentType.APPLICATION_JSON));
		ScheduledFuture<?> deadline;
		synchronized (getLock()) {
			if (isClosed()) throw new IOException("Клиент Telegram закрыт.");
			getRequests().add(request);
			deadline = getDeadlines().schedule(request::cancel, 45, TimeUnit.SECONDS);
		}
		try {
			return getClient().execute(request, response -> {
				if (response.getEntity() == null) throw new IOException("Пустой ответ Telegram.");
				try (java.io.InputStream stream = response.getEntity().getContent()) {
					byte[] data = stream.readNBytes(4194305);
					if (data.length > 4194304) {
						request.cancel();
						throw new IOException("Превышен размер ответа Telegram.");
					}
					return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
				}
			});
		} catch (IOException | RuntimeException _) {
			throw new IOException("Не удалось выполнить запрос Telegram.");
		} finally {
			deadline.cancel(false);
			synchronized (getLock()) {
				getRequests().remove(request);
			}
		}
	}

	@Override
	public void close() {
		HttpPost[] active;
		synchronized (getLock()) {
			if (isClosed()) return;
			setClosed(true);
			active = getRequests().toArray(HttpPost[]::new);
			getRequests().clear();
		}
		Stream.of(active).forEach(HttpPost::cancel);
		getDeadlines().shutdownNow();
		try {
			getClient().close();
		} catch (IOException _) {
			Informer.send("Не удалось закрыть клиент Telegram.");
		}
	}

	@Getter(AccessLevel.PRIVATE)
	private static final class SocksSocket extends Socket {
		private final String type;
		private final InetSocketAddress proxy;
		private final String username;
		private final String password;

		private SocksSocket(String type, InetSocketAddress proxy, String username, String password) {
			super(Proxy.NO_PROXY);
			this.type = type;
			this.proxy = proxy;
			this.username = username;
			this.password = password;
		}

		@Override
		public void connect(SocketAddress endpoint, int timeout) throws IOException {
			if (!(endpoint instanceof InetSocketAddress host)) throw new IOException("Invalid SOCKS destination");
			try {
				setSoTimeout(30000);
				super.connect(getProxy(), timeout);
				DataInputStream input = new DataInputStream(getInputStream());
				DataOutputStream output = new DataOutputStream(getOutputStream());
				if (getType().equals("SOCKS4")) connect4(input, output, host);
				else connect5(input, output, host);
			} catch (IOException | RuntimeException exception) {
				try {
					close();
				} catch (IOException closeException) {
					exception.addSuppressed(closeException);
				}
				throw exception;
			}
		}

		private void connect4(DataInputStream input, DataOutputStream output, InetSocketAddress host) throws IOException {
			if (getUsername().indexOf(0) != -1) throw new IOException("Invalid SOCKS4 username");
			output.writeByte(4);
			output.writeByte(1);
			output.writeShort(host.getPort());
			output.writeInt(1);
			output.write(getUsername().getBytes(StandardCharsets.UTF_8));
			output.writeByte(0);
			output.write(host.getHostString().getBytes(StandardCharsets.US_ASCII));
			output.writeByte(0);
			output.flush();
			if (input.readUnsignedByte() != 0 || input.readUnsignedByte() != 90) throw new IOException("SOCKS4 refused connection");
			input.readFully(new byte[6]);
		}

		private void connect5(DataInputStream input, DataOutputStream output, InetSocketAddress host) throws IOException {
			boolean authenticate = !getUsername().isEmpty();
			output.write(new byte[]{5, 1, (byte) (authenticate ? 2 : 0)});
			output.flush();
			if (input.readUnsignedByte() != 5 || input.readUnsignedByte() != (authenticate ? 2 : 0)) throw new IOException("SOCKS5 authentication rejected");
			if (authenticate) {
				byte[] user = getUsername().getBytes(StandardCharsets.UTF_8);
				byte[] secret = getPassword().getBytes(StandardCharsets.UTF_8);
				if (user.length > 255 || secret.length > 255 || secret.length == 0) throw new IOException("Invalid SOCKS5 credentials");
				output.writeByte(1);
				output.writeByte(user.length);
				output.write(user);
				output.writeByte(secret.length);
				output.write(secret);
				output.flush();
				if (input.readUnsignedByte() != 1 || input.readUnsignedByte() != 0) throw new IOException("SOCKS5 authentication failed");
			}
			byte[] domain = host.getHostString().getBytes(StandardCharsets.US_ASCII);
			output.write(new byte[]{5, 1, 0, 3, (byte) domain.length});
			output.write(domain);
			output.writeShort(host.getPort());
			output.flush();
			if (input.readUnsignedByte() != 5 || input.readUnsignedByte() != 0 || input.readUnsignedByte() != 0) throw new IOException("SOCKS5 refused connection");
			int length = switch (input.readUnsignedByte()) {
				case 1 -> 4;
				case 3 -> input.readUnsignedByte();
				case 4 -> 16;
				default -> throw new IOException("Invalid SOCKS5 address");
			};
			input.readFully(new byte[length + 2]);
		}
	}
}