package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import java.sql.Connection;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;

import tools.jackson.databind.json.JsonMapper;

/**
 * The export reads in ONE transaction at REPEATABLE_READ (a snapshot in PostgreSQL). H2 cannot show the
 * difference between the levels with the data of a test, so this looks at the transaction itself: while
 * the first query of the export runs, the level and the read-only flag are the ones asked for.
 */
class BackupSnapshotIsolationTest extends BackupApiTestSupport {

	@MockitoSpyBean
	private JdbcTemplate spiedJdbc;

	@Autowired
	BackupSnapshotIsolationTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper, jdbc, donors);
	}

	@Test
	@DisplayName("B-8: Dado uma exportação, quando lê o primeiro dado, então a transação é somente leitura e REPEATABLE_READ")
	void theExportReadsInOneRepeatableReadTransaction() throws Exception {
		// Arrange
		createRealAdministrator();
		AtomicReference<Integer> isolation = new AtomicReference<>();
		AtomicReference<Boolean> readOnly = new AtomicReference<>();
		doAnswer(invocation -> {
			isolation.set(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel());
			readOnly.set(TransactionSynchronizationManager.isCurrentTransactionReadOnly());
			return invocation.callRealMethod();
		}).when(spiedJdbc).query(anyString(), any(RowCallbackHandler.class));

		// Act
		export(PASSWORD, PASSWORD);

		// Assert
		assertThat(isolation.get()).isEqualTo(Connection.TRANSACTION_REPEATABLE_READ);
		assertThat(readOnly.get()).isTrue();
	}
}
