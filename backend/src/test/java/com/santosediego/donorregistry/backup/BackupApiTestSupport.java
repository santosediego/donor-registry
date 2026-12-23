package com.santosediego.donorregistry.backup;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.settings.LogoImages;
import com.santosediego.donorregistry.support.DonorDatabase;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.LoggedInAdministrator;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/**
 * Base of the backup API tests: the first use support (a known setup code, no administrator at the start
 * of each test) on its own H2 without the seed donors (Liquibase context "prod"), so each test knows every
 * row. After each test the donors, the settings and the logo are put back as a new installation has them.
 * All data is fictitious.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:donor_registry_backup_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.liquibase.contexts=prod" })
abstract class BackupApiTestSupport extends FirstUseApiTestSupport {

	static final String PASSWORD = "senha do backup de teste";

	protected final JdbcTemplate jdbc;
	protected final DonorRepository donors;

	@Autowired
	BackupApiTestSupport(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
		this.jdbc = jdbc;
		this.donors = donors;
	}

	@BeforeEach
	@AfterEach
	void startAndLeaveAsANewInstallation() {
		wipeData();
	}

	/** No donor, no settings, no logo: the way a new installation is. */
	protected void wipeData() {
		jdbc.update("DELETE FROM tb_address");
		jdbc.update("DELETE FROM tb_donor");
		jdbc.update("UPDATE tb_entity_settings SET name = NULL, phone = NULL, email = NULL");
		jdbc.update("UPDATE tb_entity_logo SET content = NULL, content_type = NULL");
	}

	/** The state of a new installation again, with the setup code loaded: what a restoration starts from. */
	protected void startNewInstallation() {
		accounts.deleteAll();
		wipeData();
		codeFile.delete();
		loadTheCode();
	}

	/** Creates the administrator through the real first use route (the code of the test), returns its password. */
	protected String createRealAdministrator() throws Exception {
		String password = com.santosediego.donorregistry.support.TestPasswords.next();
		createAdmin(code, "diego", password).andReturn();
		return password;
	}

	/** Three donors: with address, without address and with a decomposed accent; settings and a logo. */
	protected Map<String, String> populate() {
		DonorDatabase database = new DonorDatabase(donors, jdbc);
		String withAddress = TestCpf.next();
		String withoutAddress = TestCpf.next();
		database.saveDonorWithAddress(withAddress);
		database.saveDonorWithoutAddress(withoutAddress);
		jdbc.update("UPDATE tb_entity_settings SET name = ?, phone = ?, email = ?, updated_at = ?",
				"Fundacao Ficticia Exemplo", "31999990000", "contato@exemplo.invalid",
				Timestamp.from(Instant.parse("2024-05-06T07:08:09Z")));
		jdbc.update("UPDATE tb_entity_logo SET content = ?, content_type = 'image/png'", LogoImages.png(20, 10));
		return Map.of("withAddress", withAddress, "withoutAddress", withoutAddress);
	}

	protected ResultActions export(String password, String confirmation) throws Exception {
		return mockMvc.perform(post("/backup/export").with(LoggedInAdministrator.loggedIn()).with(csrf().asHeader())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("password", password, "confirmation", confirmation))));
	}

	protected byte[] exportedFile(String password) throws Exception {
		return export(password, password).andReturn().getResponse().getContentAsByteArray();
	}

	protected static boolean contains(byte[] file, String text) {
		return new String(file, StandardCharsets.ISO_8859_1)
				.contains(new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1));
	}

}
