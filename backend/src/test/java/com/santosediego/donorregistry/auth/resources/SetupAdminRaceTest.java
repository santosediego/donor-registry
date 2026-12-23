package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/**
 * The safety net of the unique administrator in the database: when the first question "is there an
 * administrator?" does not see the one that exists, as when two requests arrive together, the save
 * is refused by the database and the answer must be the one of a system already set up.
 *
 * Like DonorResourceCpfRaceTest, the only place with Mockito: a spy makes the first count "blind"
 * (the one after the refused save answers the truth). The annotation changes the Spring context, so this class
 * lives apart. The same race with real threads is in SetupAdminConcurrencyTest.
 */
@ExtendWith(OutputCaptureExtension.class)
@MockitoSpyBean(types = UserAccountRepository.class)
class SetupAdminRaceTest extends FirstUseApiTestSupport {

	@Autowired
	SetupAdminRaceTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@Test
	@DisplayName("Dado que a checagem prévia não enxerga o administrador, quando cria outro com o código certo, então responde 404 como o sistema já configurado e continua uma só linha")
	void lostRaceAnswersNotFoundAndKeepsOneRow(CapturedOutput output) throws Exception {
		// Arrange
		UserAccount winner = accounts.save(
				new UserAccountFactory(new PasswordHasher()).newAccount("vencedor.teste", TestPasswords.next()));
		String winnerHash = winner.getPasswordHash();
		// The first question is blind (0); the one after the refused save sees the winner (1, the real answer)
		doReturn(0L).doReturn(1L).when(accounts).count();
		String password = TestPasswords.next();
		Instant before = Instant.now();

		// Act
		ResultActions result = createAdmin(code, "perdedor.teste", password);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 404, "Recurso não encontrado", "Recurso não encontrado.", SETUP + "/admin", before,
				after);
		String body = result.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("perdedor.teste").doesNotContain("vencedor.teste").doesNotContain(password);
		assertThat(accounts.findAll()).singleElement().satisfies(account -> {
			assertThat(account.getId()).isEqualTo(winner.getId());
			assertThat(account.getUsername()).isEqualTo("vencedor.teste");
			assertThat(account.getPasswordHash()).isEqualTo(winnerHash);
		});
		assertThat(output.getAll()).doesNotContain("Administrator created").doesNotContain("perdedor.teste")
				.doesNotContain("vencedor.teste").doesNotContain(password);
	}
}
