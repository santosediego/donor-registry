package com.santosediego.donorregistry.backup.services;

import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.auth.services.validation.UsernamePolicy;
import com.santosediego.donorregistry.backup.dto.BackupModels;
import com.santosediego.donorregistry.backup.services.exceptions.BackupInvalidContentException;
import com.santosediego.donorregistry.donor.dto.AddressRequestDTO;
import com.santosediego.donorregistry.donor.dto.DonorRequestDTO;
import com.santosediego.donorregistry.donor.entities.enums.BloodType;
import com.santosediego.donorregistry.donor.entities.enums.Gender;
import com.santosediego.donorregistry.donor.entities.enums.MaritalStatus;
import com.santosediego.donorregistry.donor.entities.enums.State;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidEnumValueException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;

/**
 * Puts the content of a backup into the database, ALL OR NOTHING: one transaction, and any problem (a rule
 * of the system, a count that does not match, a broken JSON) throws before the commit and leaves the
 * database as it was. The order is the one in the file: administrator FIRST (the database allows only one,
 * so this insert is what decides a race with the first use route), settings, logo, then the donors in
 * blocks of 500 (the same as the CSV import), then the counts, which are checked against what was read.
 *
 * Ids are NOT kept: the database generates new ones (so no sequence is touched and a new donor cannot
 * collide), and an address is tied to its donor by the CPF, which is unique. Creation and change dates ARE
 * kept, which is why this uses plain SQL: the entities rewrite createdAt at every insert. The rules of a
 * donor are the same as the API's: DonorRequestDTO and the same Validator and enums.
 */
@Component
public class BackupRestorer {

	private static final int BLOCK = 500;
	private static final int MAX_PROBLEMS = 20;
	private static final int MAX_LOGO_BYTES = 1_048_576;
	private static final int MAX_HASH_LENGTH = 255;

	private static final String INSERT_ADMINISTRATOR = "INSERT INTO tb_user_account (username, password_hash, "
			+ "recovery_code_hash, created_at, updated_at) VALUES (?, ?, ?, ?, ?)";
	private static final String UPDATE_SETTINGS = "UPDATE tb_entity_settings SET name = ?, phone = ?, email = ?, "
			+ "created_at = ?, updated_at = ?";
	private static final String INSERT_SETTINGS = "INSERT INTO tb_entity_settings (name, phone, email, created_at, "
			+ "updated_at) VALUES (?, ?, ?, ?, ?)";
	private static final String UPDATE_LOGO = "UPDATE tb_entity_logo SET content = ?, content_type = ?, "
			+ "created_at = ?, updated_at = ?";
	private static final String INSERT_LOGO = "INSERT INTO tb_entity_logo (content, content_type, created_at, "
			+ "updated_at) VALUES (?, ?, ?, ?)";
	private static final String INSERT_DONOR = "INSERT INTO tb_donor (name, cpf, rg, birth_date, gender, "
			+ "marital_status, blood_type, phone, weight, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
	private static final int[] DONOR_TYPES = { Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.DATE, Types.VARCHAR,
			Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.NUMERIC, Types.TIMESTAMP, Types.TIMESTAMP };
	private static final String INSERT_ADDRESS = "INSERT INTO tb_address (street, street_number, complement, "
			+ "neighborhood, zip_code, city, state, donor_id) VALUES (?, ?, ?, ?, ?, ?, ?, "
			+ "(SELECT id FROM tb_donor WHERE cpf = ?))";
	private static final int[] ADDRESS_TYPES = { Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR,
			Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR };

	private final JdbcTemplate jdbc;
	private final Validator validator;
	private final JsonMapper mapper;

	public BackupRestorer(JdbcTemplate jdbc, Validator validator, BackupJson json) {
		this.jdbc = jdbc;
		this.validator = validator;
		this.mapper = json.mapper();
	}

	/** What was restored; the administrator's id is for the log and for closing the first use. */
	public record Restored(Long administratorId, int donors, int addresses) {
	}

	@Transactional
	public Restored restore(InputStream json) {
		try (JsonParser parser = mapper.createParser(json)) {
			return read(parser);
		} catch (JacksonException e) {
			// The library's message may quote the text around the error: drop it
			throw new BackupInvalidContentException("O conteúdo do backup está corrompido ou incompleto.");
		}
	}

	private Restored read(JsonParser parser) {
		expect(parser.nextToken() == JsonToken.START_OBJECT);
		expect(property(parser, "format") && parser.nextToken().isScalarValue()
				&& BackupFormat.NAME.equals(parser.getString()));
		expect(property(parser, "formatVersion") && parser.nextToken().isNumeric()
				&& parser.getIntValue() == BackupHeader.CURRENT_VERSION);
		expect(property(parser, "createdAt") && parser.nextToken().isScalarValue());

		expect(property(parser, "administrator") && parser.nextToken() == JsonToken.START_OBJECT);
		Long administratorId = restoreAdministrator(mapper.readValue(parser, BackupModels.Administrator.class));

		expect(property(parser, "settings") && parser.nextToken() == JsonToken.START_OBJECT);
		restoreSettings(mapper.readValue(parser, BackupModels.Settings.class));

		expect(property(parser, "logo"));
		int logo = 0;
		if (parser.nextToken() == JsonToken.START_OBJECT) {
			restoreLogo(mapper.readValue(parser, BackupModels.Logo.class));
			logo = 1;
		} else {
			expect(parser.currentToken() == JsonToken.VALUE_NULL);
		}

		expect(property(parser, "donors") && parser.nextToken() == JsonToken.START_ARRAY);
		int[] donorsAndAddresses = restoreDonors(parser);

		expect(property(parser, "counts") && parser.nextToken() == JsonToken.START_OBJECT);
		BackupModels.Counts counts = mapper.readValue(parser, BackupModels.Counts.class);
		expect(parser.nextToken() == JsonToken.END_OBJECT);
		if (counts.donors() != donorsAndAddresses[0] || counts.addresses() != donorsAndAddresses[1]
				|| counts.logo() != logo) {
			throw new BackupInvalidContentException("As contagens do arquivo não conferem com o seu conteúdo.");
		}
		return new Restored(administratorId, donorsAndAddresses[0], donorsAndAddresses[1]);
	}

	private Long restoreAdministrator(BackupModels.Administrator admin) {
		Problems problems = new Problems();
		String username = admin.username();
		if (username == null || !UsernamePolicy.validate(username).isEmpty()
				|| !UsernamePolicy.normalize(username).equals(username)) {
			problems.add("administrador: nome de usuário inválido.");
		}
		if (!isHash(admin.passwordHash())) {
			problems.add("administrador: senha inválida.");
		}
		if (admin.recoveryCodeHash() != null && !isHash(admin.recoveryCodeHash())) {
			problems.add("administrador: código de recuperação inválido.");
		}
		Instant createdAt = instant(admin.createdAt(), true, problems, "administrador");
		Instant updatedAt = instant(admin.updatedAt(), false, problems, "administrador");
		problems.throwIfAny();
		jdbc.update(INSERT_ADMINISTRATOR, username, admin.passwordHash(), admin.recoveryCodeHash(), local(createdAt),
				local(updatedAt));
		return jdbc.queryForObject("SELECT id FROM tb_user_account WHERE username = ?", Long.class, username);
	}

	private void restoreSettings(BackupModels.Settings settings) {
		Problems problems = new Problems();
		if (settings.name() != null && settings.name().length() > 120) {
			problems.add("configurações: nome grande demais.");
		}
		if (settings.phone() != null && !settings.phone().matches("\\d{10,11}")) {
			problems.add("configurações: telefone inválido.");
		}
		if (settings.email() != null && settings.email().length() > 120) {
			problems.add("configurações: e-mail grande demais.");
		}
		Instant createdAt = instant(settings.createdAt(), false, problems, "configurações");
		Instant updatedAt = instant(settings.updatedAt(), false, problems, "configurações");
		problems.throwIfAny();
		// An empty file (a settings row with nothing) gives createdAt null: the row of the migration keeps its own
		Object[] values = { settings.name(), settings.phone(), settings.email(),
				local(createdAt == null ? Instant.now() : createdAt), local(updatedAt) };
		if (jdbc.update(UPDATE_SETTINGS, values) == 0) {
			jdbc.update(INSERT_SETTINGS, values);
		}
	}

	private void restoreLogo(BackupModels.Logo logo) {
		Problems problems = new Problems();
		byte[] content = null;
		if (!"image/png".equals(logo.contentType()) && !"image/jpeg".equals(logo.contentType())) {
			problems.add("logo: tipo de imagem inválido.");
		}
		try {
			content = logo.content() == null ? null : Base64.getDecoder().decode(logo.content());
		} catch (IllegalArgumentException e) {
			problems.add("logo: conteúdo inválido.");
		}
		if (content == null || content.length == 0 || content.length > MAX_LOGO_BYTES) {
			problems.add("logo: tamanho inválido.");
		}
		Instant createdAt = instant(logo.createdAt(), true, problems, "logo");
		Instant updatedAt = instant(logo.updatedAt(), false, problems, "logo");
		problems.throwIfAny();
		Object[] values = { content, logo.contentType(), local(createdAt), local(updatedAt) };
		if (jdbc.update(UPDATE_LOGO, values) == 0) {
			jdbc.update(INSERT_LOGO, values);
		}
	}

	private int[] restoreDonors(JsonParser parser) {
		int donors = 0;
		int addresses = 0;
		Set<String> cpfs = new HashSet<>();
		List<Object[]> donorRows = new ArrayList<>();
		List<Object[]> addressRows = new ArrayList<>();
		Problems problems = new Problems();
		while (parser.nextToken() == JsonToken.START_OBJECT) {
			BackupModels.Donor donor = mapper.readValue(parser, BackupModels.Donor.class);
			donors++;
			String where = "doador " + donors;
			if (donor.cpf() != null && !cpfs.add(donor.cpf())) {
				problems.add(where + ": CPF repetido no arquivo.");
			}
			Object[] row = validateDonor(donor, where, problems);
			donorRows.add(row);
			if (donor.address() != null) {
				addresses++;
				BackupModels.Address a = donor.address();
				addressRows.add(new Object[] { a.street(), a.number(), blankToNull(a.complement()), a.neighborhood(),
						a.zipCode(), a.city(), a.state(), donor.cpf() });
			}
			if (donorRows.size() == BLOCK) {
				flush(donorRows, addressRows, problems);
			}
		}
		expect(parser.currentToken() == JsonToken.END_ARRAY);
		flush(donorRows, addressRows, problems);
		return new int[] { donors, addresses };
	}

	// Nothing of a block is written once there is any problem: the transaction is thrown away anyway
	private void flush(List<Object[]> donorRows, List<Object[]> addressRows, Problems problems) {
		problems.throwIfAny();
		if (!donorRows.isEmpty()) {
			jdbc.batchUpdate(INSERT_DONOR, donorRows, DONOR_TYPES);
		}
		if (!addressRows.isEmpty()) {
			jdbc.batchUpdate(INSERT_ADDRESS, addressRows, ADDRESS_TYPES);
		}
		donorRows.clear();
		addressRows.clear();
	}

	// The same rules as the API: DonorRequestDTO with its Validator, and the enums
	private Object[] validateDonor(BackupModels.Donor donor, String where, Problems problems) {
		LocalDate birthDate = null;
		try {
			birthDate = donor.birthDate() == null ? null : LocalDate.parse(donor.birthDate());
		} catch (DateTimeParseException e) {
			problems.add(where + ": data de nascimento inválida.");
		}
		AddressRequestDTO address = donor.address() == null ? null
				: new AddressRequestDTO(donor.address().street(), donor.address().number(), donor.address().complement(),
						donor.address().neighborhood(), donor.address().zipCode(), donor.address().city(),
						donor.address().state());
		DonorRequestDTO dto = new DonorRequestDTO(donor.name(), donor.cpf(), donor.rg(), birthDate, donor.gender(),
				donor.maritalStatus(), donor.bloodType(), donor.phone(), donor.weight(), address);
		// Sorted: the validator gives no order
		validator.validate(dto).stream().map(ConstraintViolation::getMessage).sorted()
				.forEach(message -> problems.add(where + ": " + message));
		checkEnum(() -> Gender.fromId(donor.gender()), where + ": gênero inválido.", problems);
		checkEnum(() -> MaritalStatus.fromId(donor.maritalStatus()), where + ": estado civil inválido.", problems);
		checkEnum(() -> BloodType.fromId(donor.bloodType()), where + ": tipo sanguíneo inválido.", problems);
		if (donor.address() != null) {
			checkEnum(() -> State.fromId(donor.address().state()), where + ": a UF do endereço é inválida.", problems);
		}
		Instant createdAt = instant(donor.createdAt(), true, problems, where);
		Instant updatedAt = instant(donor.updatedAt(), false, problems, where);
		BigDecimal weight = donor.weight() == null ? null : donor.weight().setScale(1, java.math.RoundingMode.HALF_UP);
		return new Object[] { donor.name(), donor.cpf(), blankToNull(donor.rg()), birthDate, donor.gender(),
				donor.maritalStatus(), donor.bloodType(), donor.phone(), weight, local(createdAt), local(updatedAt) };
	}

	private static void checkEnum(java.util.function.Supplier<?> parse, String message, Problems problems) {
		try {
			parse.get();
		} catch (InvalidEnumValueException e) {
			problems.add(message); // the exception's own message quotes the value: not used
		}
	}

	private static boolean isHash(String value) {
		return value != null && value.startsWith("$argon2") && value.length() <= MAX_HASH_LENGTH;
	}

	private static Instant instant(String text, boolean required, Problems problems, String where) {
		if (text == null) {
			if (required) {
				problems.add(where + ": data de criação ausente.");
			}
			return null;
		}
		try {
			return Instant.parse(text);
		} catch (DateTimeParseException e) {
			problems.add(where + ": data inválida.");
			return null;
		}
	}

	// TIMESTAMP columns hold UTC without a zone
	private static LocalDateTime local(Instant instant) {
		return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}

	// Next token must be the property with this name
	private static boolean property(JsonParser parser, String name) {
		return parser.nextToken() == JsonToken.PROPERTY_NAME && name.equals(parser.currentName());
	}

	private static void expect(boolean condition) {
		if (!condition) {
			throw new BackupInvalidContentException("A estrutura do backup não é a esperada.");
		}
	}

	/** At most MAX_PROBLEMS messages, in the order found. */
	private static final class Problems {

		private final List<String> messages = new ArrayList<>();

		void add(String message) {
			if (messages.size() < MAX_PROBLEMS) {
				messages.add(message);
			}
		}

		void throwIfAny() {
			if (!messages.isEmpty()) {
				throw new BackupInvalidContentException(messages);
			}
		}
	}
}
