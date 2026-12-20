package net.dehasher.hlib.database;

import com.mysql.cj.conf.ConnectionUrl;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.OfflineTest;
import net.dehasher.hlib.Tools;
import net.dehasher.hlib.data.HPlayer;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mariadb.jdbc.Configuration;
import org.mockito.InOrder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import java.math.BigDecimal;
import java.sql.*;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MySQLTest implements OfflineTest {
	private static final String DEBIT = "UPDATE wallets SET balance = balance - ? WHERE id = ?";
	private static final String PURCHASE = "INSERT INTO purchases (player_id, price) VALUES (?, ?)";
	private static final String ACQUIRE = "SELECT GET_LOCK(?, ?)";
	private static final String RELEASE = "SELECT RELEASE_LOCK(?)";
	private static final String LOCK = "example:purchase-1";
	private final Connection connection = mock(Connection.class);
	private HikariConfig config;

	@AutoClose
	private final MockedConstruction<HikariDataSource> pools = mockConstruction(HikariDataSource.class, (pool, context) -> {
		config = (HikariConfig) context.arguments().getFirst();
		when(pool.getConnection()).thenReturn(connection);
	});

	private MySQL open(String driver, String url) {
		try (MockedStatic<Informer> _ = mockStatic(Informer.class)) {
			MySQL database = new MySQL("localhost:3306", "example", "user", "", url, driver, null, null, null, null);
			assertTrue(database.isEnabled());
			return database;
		}
	}

	private MySQL open() {
		return open("mariadb", null);
	}

	@ParameterizedTest
	@CsvSource({
			"mariadb, '', '?connectTimeout=5000&socketTimeout=60000', 5000, 60000",
			"mysql, '?', '?connectTimeout=5000&socketTimeout=60000', 5000, 60000",
			"mariadb, '?SOCKETTIMEOUT=0&', '?SOCKETTIMEOUT=0&connectTimeout=5000', 5000, 0",
			"mysql, '?socketTimeout=0', '?socketTimeout=0&connectTimeout=5000', 5000, 0",
			"mysql, '?connectTimeout=50&socketTimeout=200', '?connectTimeout=50&socketTimeout=200', 50, 200",
			"mysql, '?CONNECTTIMEOUT=50', '?CONNECTTIMEOUT=50&connectTimeout=5000&socketTimeout=60000', 5000, 60000",
			"mariadb, '?connectTimeoutExtra=9&socketTimeout=123', '?connectTimeoutExtra=9&socketTimeout=123&connectTimeout=5000', 5000, 123"
	})
	void defaultsRespectDriverCaseRulesAndExplicitZero(String driver, String suffix, String expected, int connect, int socket) throws SQLException {
		open(driver, "jdbc:<driver>://<address>/<database>" + suffix);
		assertEquals("jdbc:" + driver + "://localhost:3306/example" + expected, config.getJdbcUrl());
		assertEquals(5000, config.getConnectionTimeout());
		if (driver.equals("mariadb")) {
			Configuration parsed = Configuration.parse(config.getJdbcUrl());
			assertEquals(connect, parsed.connectTimeout());
			assertEquals(socket, parsed.socketTimeout());
		} else {
			Properties parsed = ConnectionUrl.getConnectionUrlInstance(config.getJdbcUrl(), null).getConnectionArgumentsAsProperties();
			assertEquals(Integer.toString(connect), parsed.getProperty("connectTimeout"));
			assertEquals(Integer.toString(socket), parsed.getProperty("socketTimeout"));
		}
	}

	@Test
	void shutdownPreventsNewTransactionsEvenWhenPoolRemainsReachable() {
		MySQL database = open(null, null);
		assertEquals("jdbc:mysql://localhost:3306/example?useUnicode=true&characterEncoding=UTF-8&connectTimeout=5000&socketTimeout=60000", config.getJdbcUrl());
		HikariDataSource pool = pools.constructed().getFirst();
		database.shutdown();
		assertFalse(database.isEnabled());
		assertThrows(SQLException.class, () -> database.transaction(transaction -> fail()));
		verify(pool).isClosed();
		verify(pool).close();
		verifyNoMoreInteractions(pool);
	}

	private PreparedStatement statement(String sql, int parameters) throws SQLException {
		return statement(sql, parameters, false);
	}

	private PreparedStatement statement(String sql, int parameters, boolean generatedKeys) throws SQLException {
		PreparedStatement statement = mock(PreparedStatement.class);
		ParameterMetaData metadata = mock(ParameterMetaData.class);
		when(metadata.getParameterCount()).thenReturn(parameters);
		when(statement.getParameterMetaData()).thenReturn(metadata);
		if (generatedKeys) when(connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)).thenReturn(statement);
		else when(connection.prepareStatement(sql)).thenReturn(statement);
		return statement;
	}

	private ResultSet rows(PreparedStatement statement) throws SQLException {
		ResultSet result = mock(ResultSet.class);
		when(result.next()).thenReturn(true, false);
		when(statement.executeQuery()).thenReturn(result);
		return result;
	}

	@Test
	void debitAndGeneratedKeyUseOneConnectionAndCloseResourcesBeforeCommit() throws SQLException {
		MySQL database = open();
		PreparedStatement debit = statement(DEBIT, 2);
		when(debit.executeUpdate()).thenReturn(1);
		PreparedStatement insert = statement(PURCHASE, 2, true);
		when(insert.executeUpdate()).thenReturn(1);
		ResultSet keys = mock(ResultSet.class);
		when(insert.getGeneratedKeys()).thenReturn(keys);
		when(keys.next()).thenReturn(true);
		when(keys.getLong(1)).thenReturn(4_000_000_000L);
		BigDecimal price = new BigDecimal("19.99");

		long id = database.transaction(transaction -> {
			assertEquals(1, transaction.update(DEBIT, price, 42));
			return transaction.insert(PURCHASE, 42, price);
		});

		assertEquals(4_000_000_000L, id);
		assertEquals(1, mockingDetails(pools.constructed().getFirst()).getInvocations().size());
		InOrder order = inOrder(connection, debit, insert, keys);
		order.verify(connection).setAutoCommit(false);
		order.verify(debit).setBigDecimal(1, price);
		order.verify(debit).setInt(2, 42);
		order.verify(debit).executeUpdate();
		order.verify(debit).close();
		order.verify(insert).setInt(1, 42);
		order.verify(insert).setBigDecimal(2, price);
		order.verify(insert).executeUpdate();
		order.verify(keys).close();
		order.verify(insert).close();
		order.verify(connection).commit();
		order.verify(connection).close();
		verify(connection, never()).rollback();
	}

	@Test
	void failedCommitNeverPublishesThePlayerIdentityOrRetriesTheInsert() throws SQLException {
		MySQL database = open();
		PreparedStatement insert = statement("INSERT INTO hlib_player (name) VALUES (?) ON DUPLICATE KEY UPDATE id = id", 1);
		PreparedStatement select = statement("SELECT id, name FROM hlib_player WHERE name = ? FOR UPDATE", 1);
		ResultSet identity = rows(select);
		when(identity.getInt("id")).thenReturn(301);
		when(identity.getString("name")).thenReturn("AlexTest");
		SQLException lost = new SQLException("Connection lost during commit");
		doThrow(lost).when(connection).commit();
		try (MockedStatic<Tools> tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
			tools.when(Tools::getMySQL).thenReturn(database);
			IllegalStateException failure = assertThrows(IllegalStateException.class, () -> HPlayer.createHPlayer("alextest"));
			assertSame(lost, failure.getCause());
		}
		assertNull(HPlayer.getHPlayer(301));
		assertNull(HPlayer.getHPlayer("AlexTest"));
		verify(insert).executeUpdate();
		verify(select).setString(1, "alextest");
		InOrder order = inOrder(connection, identity, select);
		order.verify(identity).close();
		order.verify(select).close();
		order.verify(connection).commit();
		order.verify(connection).rollback();
		order.verify(connection).close();
	}

	@Test
	void transactionCannotEscapeTheOwnerThreadOrTheCallback() throws Exception {
		MySQL database = open();
		MySQL.Transaction closed = database.transaction(transaction -> {
			FutureTask<SQLException> foreign = new FutureTask<>(() -> assertThrows(SQLException.class, () -> transaction.update(DEBIT, 10, 42)));
			new Thread(foreign, "transaction-test").start();
			try {
				assertEquals("Transaction belongs to another thread", foreign.get(5, TimeUnit.SECONDS).getMessage());
			} catch (Exception exception) {
				throw new SQLException(exception);
			}
			return transaction;
		});
		assertThrows(SQLException.class, () -> closed.insert(PURCHASE, 42, 10));
		assertThrows(SQLException.class, () -> closed.query("SELECT 1", ResultSet::next));
		assertThrows(SQLException.class, () -> closed.batch(DEBIT, List.of()));
		verify(connection).setAutoCommit(false);
		verify(connection).commit();
		verify(connection).close();
		verifyNoMoreInteractions(connection);
	}

	@Test
	void batchBindsRowsInOrderIncludingSqlNullAndAcceptsUnknownCounts() throws SQLException {
		MySQL database = open();
		PreparedStatement batch = statement(PURCHASE, 2);
		when(batch.executeBatch()).thenReturn(new int[]{1, Statement.SUCCESS_NO_INFO});
		int[] counts = database.transaction(transaction -> {
			assertArrayEquals(new int[0], transaction.batch(PURCHASE, List.of()));
			verifyNoInteractions(batch);
			return transaction.batch(PURCHASE, List.of(new Object[]{42, 50}, new Object[]{43, null}));
		});
		assertArrayEquals(new int[]{1, Statement.SUCCESS_NO_INFO}, counts);
		InOrder order = inOrder(batch, connection);
		order.verify(batch).setInt(1, 42);
		order.verify(batch).setInt(2, 50);
		order.verify(batch).addBatch();
		order.verify(batch).clearParameters();
		order.verify(batch).setInt(1, 43);
		order.verify(batch).setNull(2, Types.NULL);
		order.verify(batch).addBatch();
		order.verify(batch).executeBatch();
		order.verify(connection).commit();
	}

	@Test
	void wrongParameterCountInLaterRowRejectsWholeBatchBeforeExecution() throws SQLException {
		MySQL database = open();
		PreparedStatement batch = statement(PURCHASE, 2);
		List<Object[]> rows = List.of(new Object[]{1, 10}, new Object[]{2});
		assertThrows(SQLException.class, () -> database.transaction(transaction -> transaction.batch(PURCHASE, rows)));
		verify(batch, never()).executeBatch();
		verify(batch).close();
		verify(connection).rollback();
		verify(connection, never()).commit();
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void incompleteOrFailedBatchRollsBack(boolean incomplete) throws SQLException {
		MySQL database = open();
		PreparedStatement batch = statement(PURCHASE, 2);
		when(batch.executeBatch()).thenReturn(incomplete ? new int[]{1} : new int[]{1, Statement.EXECUTE_FAILED});
		List<Object[]> rows = List.of(new Object[]{1, 10}, new Object[]{2, 20});
		assertThrows(SQLException.class, () -> database.transaction(transaction -> transaction.batch(PURCHASE, rows)));
		verify(batch).close();
		verify(connection).rollback();
		verify(connection, never()).commit();
	}

	@ParameterizedTest
	@CsvSource({"'bad lock', 5", "'', 5", "valid, -1", "valid, 31"})
	void invalidLockIsRejectedBeforeBorrowingAConnection(String lock, int seconds) {
		MySQL database = open();
		assertThrows(IllegalArgumentException.class, () -> database.lockedTransaction(lock, seconds, transaction -> fail()));
		verifyNoInteractions(pools.constructed().getFirst());
	}

	@Test
	void timedOutLockDoesNotStartATransactionOrReleaseAnUnownedLock() throws SQLException {
		MySQL database = open();
		PreparedStatement acquire = statement(ACQUIRE, 2);
		PreparedStatement release = statement(RELEASE, 1);
		when(rows(acquire).getInt(1)).thenReturn(0);
		assertThrows(SQLException.class, () -> database.lockedTransaction(LOCK, 0, transaction -> fail()));
		verify(connection, never()).setAutoCommit(false);
		verifyNoInteractions(release);
		verify(connection).abort(any());
		verify(connection).close();
	}

	@Test
	void namedLockEnclosesTheWholeTransactionOnTheSameConnection() throws SQLException {
		MySQL database = open();
		PreparedStatement acquire = statement(ACQUIRE, 2);
		PreparedStatement release = statement(RELEASE, 1);
		PreparedStatement debit = statement(DEBIT, 2);
		when(rows(acquire).getInt(1)).thenReturn(1);
		when(rows(release).getInt(1)).thenReturn(1);
		when(debit.executeUpdate()).thenReturn(1);

		int changed = database.lockedTransaction(LOCK, 30, transaction -> transaction.update(DEBIT, 10, 42));
		assertEquals(1, changed);
		InOrder order = inOrder(acquire, connection, debit, release);
		order.verify(acquire).setString(1, LOCK);
		order.verify(acquire).setInt(2, 30);
		order.verify(acquire).close();
		order.verify(connection).setAutoCommit(false);
		order.verify(debit).executeUpdate();
		order.verify(connection).commit();
		order.verify(release).setString(1, LOCK);
		order.verify(release).close();
		order.verify(connection).close();
		verify(connection, never()).abort(any());
	}

	@Test
	void failedRollbackReleaseAbortAndClosePreserveTheOriginalFailure() throws SQLException {
		MySQL database = open();
		when(rows(statement(ACQUIRE, 2)).getInt(1)).thenReturn(1);
		PreparedStatement release = statement(RELEASE, 1);
		IllegalStateException original = new IllegalStateException("Payment refused");
		SQLException rollback = new SQLException("Rollback failed");
		SQLException unlock = new SQLException("Unlock failed");
		SQLException abort = new SQLException("Abort failed");
		SQLException close = new SQLException("Close failed");
		doThrow(rollback).when(connection).rollback();
		when(rows(release).next()).thenThrow(unlock);
		doThrow(abort).when(connection).abort(any());
		doThrow(close).when(connection).close();

		IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> database.lockedTransaction(LOCK, 1, transaction -> {
			throw original;
		}));
		assertSame(original, thrown);
		assertArrayEquals(new Throwable[]{rollback, unlock, close}, thrown.getSuppressed());
		assertArrayEquals(new Throwable[]{abort}, unlock.getSuppressed());
		InOrder order = inOrder(connection, release);
		order.verify(connection).rollback();
		order.verify(release).close();
		order.verify(connection).abort(any());
		order.verify(connection).close();
		verify(connection, never()).commit();
	}
}