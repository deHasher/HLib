package net.dehasher.hlib.database;

import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.Getter;
import lombok.Setter;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.api.MySQLTable;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.*;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

@SuppressWarnings("SqlNoDataSourceInspection")
public class MySQL {
	@Setter
	@Getter
	private boolean enabled = true;
	private HikariDataSource pool;

	@SuppressWarnings("SwitchStatementWithTooFewBranches")
	public MySQL(String address, String database, String username, String password, String url, String driver, Integer keepaliveTime, Integer connectionTimeout, Integer maxLifetime, Integer poolSize) {
		if (url == null || url.isEmpty()) url = "jdbc:<driver>://<address>/<database>?useUnicode=true&characterEncoding=UTF-8";
		if (keepaliveTime == null) keepaliveTime = 300;
		if (connectionTimeout == null) connectionTimeout = 5;
		if (maxLifetime == null) maxLifetime = 1800;
		if (poolSize == null) poolSize = 10;
		if (driver == null || driver.isEmpty()) driver = "mysql";

		String jdbc = url
				.replace("<address>", address)
				.replace("<database>", database)
				.replace("<driver>", driver);
		jdbc = withDefaultTimeout(jdbc, driver, "connectTimeout", 5000);
		jdbc = withDefaultTimeout(jdbc, driver, "socketTimeout", 60000);

		try {
			HikariConfig config = new HikariConfig();

			config.setJdbcUrl(jdbc);
			config.setUsername(username);
			config.setPassword(password);

			config.setKeepaliveTime(keepaliveTime * 1000L);
			config.setConnectionTimeout(connectionTimeout * 1000L);
			config.setMaxLifetime(maxLifetime * 1000L);

			config.setMaximumPoolSize(poolSize);
			config.setMinimumIdle(Math.max(1, poolSize / 2));

			switch (driver) {
				case "mariadb":
					config.setDriverClassName("org.mariadb.jdbc.Driver");
					break;
				default:
					config.setDriverClassName("com.mysql.cj.jdbc.Driver");
					break;
			}

			pool = new HikariDataSource(config);

			Informer.send("MySQL successfully connected!");
		} catch (Throwable t) {
			Informer.send("Failed to connect to the MySQL! (" + jdbc + ")");
			t.printStackTrace();
			setEnabled(false);
			if (pool != null && !pool.isClosed()) pool.close();
		}
	}

	private static String withDefaultTimeout(String jdbc, String driver, String name, int milliseconds) {
		int query = jdbc.indexOf("?");
		boolean ignoreCase = driver != null && driver.equals("mariadb");
		if (query >= 0 && Splitter.on("&").splitToStream(jdbc.substring(query + 1))
				.anyMatch(parameter -> parameter.regionMatches(ignoreCase, 0, name, 0, name.length())
						&& (parameter.length() == name.length() || parameter.charAt(name.length()) == '='))) return jdbc;
		String separator = query < 0 ? "?" : jdbc.endsWith("?") || jdbc.endsWith("&") ? "" : "&";
		return jdbc + separator + name + "=" + milliseconds;
	}

	@FunctionalInterface
	public interface ThrowingConsumer<T> {
		void accept(T t) throws SQLException;
	}

	@FunctionalInterface
	public interface ThrowingFunction<T, R> {
		R apply(T value) throws SQLException;
	}

	public <T> T transaction(ThrowingFunction<Transaction, T> action) throws SQLException {
		return transaction(null, 0, action);
	}

	public <T> T lockedTransaction(String lock, int timeoutSeconds, ThrowingFunction<Transaction, T> action) throws SQLException {
		if (lock == null || !lock.matches("[a-zA-Z0-9:_-]{1,64}") || timeoutSeconds < 0 || timeoutSeconds > 30) throw new IllegalArgumentException("Invalid transaction lock");
		return transaction(lock, timeoutSeconds, action);
	}

	private <T> T transaction(String lock, int timeoutSeconds, ThrowingFunction<Transaction, T> action) throws SQLException {
		Objects.requireNonNull(action, "Transaction action");
		if (!isEnabled()) throw new SQLException("MySQL is disabled");
		try (Connection connection = getConnection()) {
			if (connection == null) throw new SQLException("MySQL connection is unavailable");
			boolean locked = false;
			Throwable failure = null;
			try {
				if (lock != null) {
					try (PreparedStatement statement = connection.prepareStatement("SELECT GET_LOCK(?, ?)")) {
						statement.setString(1, lock);
						statement.setInt(2, timeoutSeconds);
						try (ResultSet result = statement.executeQuery()) {
							if (!result.next() || result.getInt(1) != 1) throw new SQLException("Transaction lock unavailable");
							locked = true;
						}
					}
				}
				connection.setAutoCommit(false);
				Transaction transaction = new Transaction(this, connection);
				try {
					T result = action.apply(transaction);
					connection.commit();
					return result;
				} catch (SQLException | RuntimeException | Error exception) {
					try {
						connection.rollback();
					} catch (SQLException rollbackFailure) {
						exception.addSuppressed(rollbackFailure);
					}
					throw exception;
				} finally {
					transaction.closed = true;
				}
			} catch (SQLException | RuntimeException | Error exception) {
				failure = exception;
				if (lock != null && !locked) {
					try {
						connection.abort(Runnable::run);
					} catch (SQLException abortFailure) {
						exception.addSuppressed(abortFailure);
					}
				}
				throw exception;
			} finally {
				if (locked) {
					try (PreparedStatement statement = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
						statement.setString(1, lock);
						try (ResultSet result = statement.executeQuery()) {
							if (!result.next() || result.getInt(1) != 1) throw new SQLException("Transaction lock release failed");
						}
					} catch (SQLException releaseFailure) {
						try {
							connection.abort(Runnable::run);
						} catch (SQLException abortFailure) {
							releaseFailure.addSuppressed(abortFailure);
						}
						if (failure != null) failure.addSuppressed(releaseFailure);
						else throw releaseFailure;
					}
				}
			}
		}
	}

	public static final class Transaction {
		private final MySQL mysql;
		private final Connection connection;
		private final Thread owner;
		private boolean closed;

		private Transaction(MySQL mysql, Connection connection) {
			this.mysql = mysql;
			this.connection = connection;
			this.owner = Thread.currentThread();
		}

		@SuppressWarnings("UnusedReturnValue")
		public int update(String query, Object... args) throws SQLException {
			checkOpen();
			try (PreparedStatement statement = connection.prepareStatement(query)) {
				mysql.prepare(statement, args);
				return statement.executeUpdate();
			}
		}

		@SuppressWarnings("UnusedReturnValue")
		public int[] batch(String query, List<Object[]> rows) throws SQLException {
			checkOpen();
			Objects.requireNonNull(rows, "Batch rows");
			if (rows.isEmpty()) return new int[0];
			try (PreparedStatement statement = connection.prepareStatement(query)) {
				int parameters = statement.getParameterMetaData().getParameterCount();
				for (Object[] row : rows) {
					if (row == null) throw new SQLException("Null batch row");
					statement.clearParameters();
					mysql.prepare(statement, row, parameters);
					statement.addBatch();
				}
				int[] result = statement.executeBatch();
				if (result.length != rows.size()) throw new SQLException("Incomplete batch result");
				if (IntStream.of(result).anyMatch(count -> count == Statement.EXECUTE_FAILED)) throw new SQLException("Batch statement failed");
				return result;
			}
		}

		public long insert(String query, Object... args) throws SQLException {
			checkOpen();
			try (PreparedStatement statement = connection.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
				mysql.prepare(statement, args);
				if (statement.executeUpdate() != 1) throw new SQLException("Expected one inserted row");
				try (ResultSet keys = statement.getGeneratedKeys()) {
					if (!keys.next()) throw new SQLException("Insert did not return a generated key");
					long key = keys.getLong(1);
					if (keys.wasNull()) throw new SQLException("Insert returned a null generated key");
					return key;
				}
			}
		}

		public <T> T query(String query, ThrowingFunction<ResultSet, T> reader, Object... args) throws SQLException {
			checkOpen();
			Objects.requireNonNull(reader, "Result reader");
			try (PreparedStatement statement = connection.prepareStatement(query)) {
				mysql.prepare(statement, args);
				try (ResultSet result = statement.executeQuery()) {
					return reader.apply(result);
				}
			}
		}

		private void checkOpen() throws SQLException {
			if (closed) throw new SQLException("Transaction is closed");
			if (owner != Thread.currentThread()) throw new SQLException("Transaction belongs to another thread");
		}
	}

	public void shutdown() {
		setEnabled(false);
		if (pool == null || pool.isClosed()) return;
		pool.close();
	}

	@SuppressWarnings("DataFlowIssue")
	private boolean execute(String query, ThrowingConsumer<ResultSet> consumer, boolean quiet, Object... args) {
		if (!isEnabled()) return false;

		try (Connection conn = getConnection() ; PreparedStatement ps = conn.prepareStatement(query)) {
			prepare(ps, args);
			if (consumer != null) {
				try (ResultSet rs = ps.executeQuery()) {
					consumer.accept(rs);
					return true;
				}
			} else {
				ps.executeUpdate();
				return true;
			}
		} catch (SQLException ex) {
			if (quiet) return true;
			handleSQLException(ex, query, args);
			return false;
		}
	}

	@SuppressWarnings("DataFlowIssue")
	private Optional<Integer> executeInsert(String query, boolean quiet, Object... args) {
		if (!isEnabled()) return Optional.empty();

		try (Connection conn = getConnection() ; PreparedStatement ps = conn.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
			prepare(ps, args);
			ps.executeUpdate();
			try (ResultSet keys = ps.getGeneratedKeys()) {
				return keys.next() ? Optional.of(keys.getInt(1)) : Optional.empty();
			}
		} catch (SQLException ex) {
			if (quiet) return Optional.empty();
			handleSQLException(ex, query, args);
		}
		return Optional.empty();
	}

	@SuppressWarnings("DataFlowIssue")
	private int[] executeBatch(String query, boolean quiet, List<Object[]> batchArgs) {
		if (!isEnabled() || batchArgs.isEmpty()) return new int[0];

		try (Connection conn = getConnection() ; PreparedStatement ps = conn.prepareStatement(query)) {
			for (Object[] args : batchArgs) {
				ps.clearParameters();
				prepare(ps, args);
				ps.addBatch();
			}

			return ps.executeBatch();
		} catch (SQLException ex) {
			if (quiet) return new int[0];
			handleSQLException(ex, query, null);
			return new int[0];
		}
	}

	private Connection getConnection() throws SQLException {
		if (!isEnabled()) return null;
		return pool.getConnection();
	}

	private void prepare(PreparedStatement ps, Object... args) throws SQLException {
		if (args == null) return;
		prepare(ps, args, ps.getParameterMetaData().getParameterCount());
	}

	private void prepare(PreparedStatement ps, Object[] args, int paramCount) throws SQLException {
		if (paramCount != args.length) throw new SQLException("Parameter count mismatch: expected " + paramCount + ", got " + args.length);
		for (int i = 0; i < args.length; i++) setObject(ps, i + 1, args[i]);
	}

	private void handleSQLException(SQLException ex, String sql, Object[] args) {
		Informer.send("SQL error executing query: " + sql);
		if (args != null && args.length > 0) Informer.send("SQL args: " + IntStream.range(0, args.length)
				.mapToObj(i -> i + " => " + args[i])
				.reduce((s1, s2) -> s1 + ", " + s2)
				.orElse(""));
		ex.printStackTrace();
	}

	@SuppressWarnings("rawtypes")
	private void setObject(PreparedStatement ps, int index, Object obj) throws SQLException {
		switch (obj) {
			case null -> ps.setNull(index, Types.NULL);
			case Byte b -> ps.setInt(index, b.intValue());
			case String s -> ps.setString(index, s);
			case Enum anEnum -> ps.setString(index, anEnum.name());
			case BigDecimal bigDecimal -> ps.setBigDecimal(index, bigDecimal);
			case Short i -> ps.setShort(index, i);
			case Integer i -> ps.setInt(index, i);
			case Long l -> ps.setLong(index, l);
			case Float v -> ps.setFloat(index, v);
			case Double v -> ps.setDouble(index, v);
			case byte[] bytes -> ps.setBytes(index, bytes);
			case Date date -> ps.setDate(index, date);
			case Time time -> ps.setTime(index, time);
			case Timestamp timestamp -> ps.setTimestamp(index, timestamp);
			case Boolean b -> ps.setBoolean(index, b);
			case InputStream inputStream -> ps.setBinaryStream(index, inputStream, -1);
			case Blob blob -> ps.setBlob(index, blob);
			case Clob clob -> ps.setClob(index, clob);
			case java.util.Date date -> ps.setTimestamp(index, new Timestamp(date.getTime()));
			case BigInteger _ -> ps.setObject(index, obj, Types.BIGINT);
			default -> ps.setObject(index, obj);
		}

	}

	public <T extends MySQLTable> Query query(T table) {
		return query(table.getValue(), true);
	}

	public Query query(String query) {
		return query(query, false);
	}

	public Query query(String query, boolean quiet) {
		return new Query(this, query, quiet);
	}

	@SuppressWarnings("UnusedReturnValue")
	public static class Query {
		private final MySQL sql;
		private final String query;
		private Object[] args = null;
		private final List<Object[]> batchArgs = Lists.newArrayList();
		private ThrowingConsumer<ResultSet> consumer = null;
		private boolean quiet;

		public Query(MySQL mySQL, String query, boolean quiet) {
			this.sql = mySQL;
			this.query = query;
			this.quiet = quiet;
		}

		public Query setArgs(Object... args) {
			this.args = args;
			return this;
		}

		public Query setQuiet(boolean quiet) {
			this.quiet = quiet;
			return this;
		}

		public Query addBatch(Object... args) {
			this.batchArgs.add(args);
			return this;
		}

		public Query setResult(ThrowingConsumer<ResultSet> consumer) {
			this.consumer = consumer;
			return this;
		}

		public boolean execute() {
			return sql.execute(query, consumer, quiet, args);
		}

		public Optional<Integer> executeInsert() {
			return sql.executeInsert(query, quiet, args);
		}

		public int[] executeBatch() {
			return sql.executeBatch(query, quiet, batchArgs);
		}
	}
}