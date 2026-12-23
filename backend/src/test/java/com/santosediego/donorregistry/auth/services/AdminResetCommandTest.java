package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.DonorDatabase;
import com.santosediego.donorregistry.support.FakeAdminTerminal;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;
import com.santosediego.donorregistry.support.TestPasswords;

/**
 * The administrator reset command against the real database (H2), with a terminal that answers for
 * the person. The real terminal (no echo, the interactive check) is not covered here: it is checked by hand.
 */
@ExtendWith(OutputCaptureExtension.class)
class AdminResetCommandTest extends LoginApiTestSupport {

	private static final Pattern CODE = Pattern.compile("[0-9A-Z]{4}(-[0-9A-Z]{4}){3}");

	@Autowired
	private PasswordHasher hasher;
	@Autowired
	private RecoveryCodeGenerator generator;
	@Autowired
	private DonorRepository donors;
	@Autowired
	private JdbcTemplate jdbc;

	private AdminResetCommand command(AdminTerminal terminal) {
		return new AdminResetCommand(accounts, hasher, generator, terminal);
	}

	private UserAccount storedAdministrator() {
		return accounts.findFirstByOrderByIdAsc().orElseThrow();
	}

	private static String shownCode(FakeAdminTerminal terminal) {
		Matcher matcher = CODE.matcher(terminal.shownText());
		assertThat(matcher.find()).as("a recovery code on the terminal").isTrue();
		return matcher.group();
	}

	@Test
	@DisplayName("Dado um administrador, quando redefine a senha, então a senha antiga deixa de entrar e a nova entra")
	void resetReplacesThePassword() throws Exception {
		// Arrange
		String newPassword = TestPasswords.next();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, newPassword, newPassword);

		// Act
		int exit = command(terminal).run();

		// Assert
		assertThat(exit).isZero();
		assertThat(loginStatus(newAddress(), USERNAME, password)).isEqualTo(401);
		assertThat(loginStatus(newAddress(), USERNAME, newPassword)).isEqualTo(204);
	}

	@Test
	@DisplayName("Dado um administrador com código de recuperação, quando redefine, então o código novo vale e o antigo não")
	void resetReplacesTheRecoveryCode() {
		// Arrange
		RecoveryCode old = generator.next();
		UserAccount account = storedAdministrator();
		account.setRecoveryCodeHash(hasher.hash(old.secret()));
		accounts.saveAndFlush(account);
		String newPassword = TestPasswords.next();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, newPassword, newPassword);

		// Act
		int exit = command(terminal).run();

		// Assert
		String storedHash = storedAdministrator().getRecoveryCodeHash();
		RecoveryCode shown = RecoveryCode.parse(shownCode(terminal)).orElseThrow();
		assertThat(exit).isZero();
		assertThat(hasher.matches(shown.secret(), storedHash)).isTrue();
		assertThat(hasher.matches(old.secret(), storedHash)).isFalse();
	}

	@Test
	@DisplayName("Dado doadores cadastrados, quando redefine o administrador, então nenhum doador é apagado")
	void resetKeepsTheDonors() {
		// Arrange
		Long donorId = new DonorDatabase(donors, jdbc).saveDonorWithoutAddress(TestCpf.next()).getId();
		long before = donors.count();
		String newPassword = TestPasswords.next();

		// Act
		int exit = command(new FakeAdminTerminal(true, newPassword, newPassword)).run();

		// Assert
		assertThat(exit).isZero();
		assertThat(before).isPositive();
		assertThat(donors.count()).isEqualTo(before);
		assertThat(donors.existsById(donorId)).isTrue();
		donors.deleteById(donorId);
	}

	@Test
	@DisplayName("Dado nenhum administrador, quando roda o comando, então recusa sem pedir senha e sem criar conta")
	void refusesWithoutAnAdministrator() {
		// Arrange
		accounts.deleteAll();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, "x", "x");

		// Act
		int exit = command(terminal).run();

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(terminal.prompts()).isEmpty();
		assertThat(accounts.count()).isZero();
	}

	@ParameterizedTest(name = "senha nova \"{0}\"")
	@ValueSource(strings = { "curta", "um espaço no fim da senha longa " })
	@DisplayName("Dado uma senha fora da política, quando redefine, então recusa sem alterar nada")
	void refusesAPasswordOutsideThePolicy(String badPassword) {
		// Arrange
		UserAccount before = storedAdministrator();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, badPassword, badPassword);

		// Act
		int exit = command(terminal).run();

		// Assert
		UserAccount after = storedAdministrator();
		assertThat(exit).isEqualTo(1);
		assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(after.getRecoveryCodeHash()).isEqualTo(before.getRecoveryCodeHash());
		assertThat(CODE.matcher(terminal.shownText()).find()).isFalse();
	}

	@Test
	@DisplayName("Dado duas digitações diferentes, quando redefine, então recusa sem alterar nada")
	void refusesWhenTheConfirmationDiffers() {
		// Arrange
		UserAccount before = storedAdministrator();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, TestPasswords.next(), TestPasswords.next());

		// Act
		int exit = command(terminal).run();

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(storedAdministrator().getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(CODE.matcher(terminal.shownText()).find()).isFalse();
	}

	@Test
	@DisplayName("Dado um terminal não interativo, quando roda o comando, então recusa sem pedir a senha e sem alterar nada")
	void refusesWithoutAnInteractiveTerminal() {
		// Arrange
		UserAccount before = storedAdministrator();
		FakeAdminTerminal terminal = new FakeAdminTerminal(false, "x", "x");

		// Act
		int exit = command(terminal).run();

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(terminal.prompts()).isEmpty();
		assertThat(storedAdministrator().getPasswordHash()).isEqualTo(before.getPasswordHash());
	}

	@Test
	@DisplayName("Dado uma redefinição, quando termina, então o código novo aparece só no terminal e o log registra o evento sem segredo")
	void showsTheCodeOnlyOnTheTerminal(CapturedOutput output) {
		// Arrange
		String newPassword = TestPasswords.next();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, newPassword, newPassword);

		// Act
		command(terminal).run();

		// Assert
		String code = shownCode(terminal);
		String secret = RecoveryCode.parse(code).orElseThrow().secret();
		assertThat(output.getAll()).contains("Administrator reset (account id=" + adminId + ").")
				.doesNotContain(code).doesNotContain(secret).doesNotContain(newPassword)
				.doesNotContain(storedAdministrator().getPasswordHash());
	}

	@Test
	@DisplayName("Dado uma sessão aberta antes, quando o administrador é redefinido, então o pedido seguinte recebe 401")
	void resetEndsTheOpenSessions() throws Exception {
		// Arrange
		var session = loggedInSession();
		assertThat(get("/donors", session).andReturn().getResponse().getStatus()).isEqualTo(200);
		String newPassword = TestPasswords.next();

		// Act
		command(new FakeAdminTerminal(true, newPassword, newPassword)).run();

		// Assert
		assertThat(get("/donors", session).andReturn().getResponse().getStatus()).isEqualTo(401);
	}

	@Test
	@DisplayName("Dado uma falha ao gravar, quando redefine, então o código não é mostrado e o comando falha")
	void showsNothingWhenSavingFails() {
		// Arrange
		UserAccountRepository failing = mock(UserAccountRepository.class);
		when(failing.findFirstByOrderByIdAsc()).thenReturn(Optional.of(storedAdministrator()));
		when(failing.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("falha simulada"));
		String newPassword = TestPasswords.next();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, newPassword, newPassword);

		// Act
		int exit = new AdminResetCommand(failing, hasher, generator, terminal).run();

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(CODE.matcher(terminal.shownText()).find()).isFalse();
	}
}
