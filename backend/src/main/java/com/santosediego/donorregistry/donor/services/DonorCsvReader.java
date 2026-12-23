package com.santosediego.donorregistry.donor.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import com.santosediego.donorregistry.donor.dto.AddressRequestDTO;
import com.santosediego.donorregistry.donor.dto.DonorRequestDTO;
import com.santosediego.donorregistry.donor.dto.ImportLineError;
import com.santosediego.donorregistry.donor.entities.enums.BloodType;
import com.santosediego.donorregistry.donor.entities.enums.Gender;
import com.santosediego.donorregistry.donor.entities.enums.MaritalStatus;
import com.santosediego.donorregistry.donor.entities.enums.State;
import com.santosediego.donorregistry.donor.services.exceptions.ImportFileTooLargeException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidEnumValueException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportFileException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportLinesException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * Reads the CSV of the export (or a spreadsheet like it) into donor requests, or refuses the whole
 * file. No database and no state kept: everything lives in the call.
 *
 * The rules of each field are the annotations of DonorRequestDTO and AddressRequestDTO, applied by
 * the Validator. Here there is only what they do not do: the structure of the CSV, what a
 * spreadsheet does to a value, dates and numbers written as text, the lists and repeated CPFs.
 */
@Component
public class DonorCsvReader {

	/** 5 MiB. The multipart limit of the server is the first barrier; this is the rule. */
	static final int MAX_BYTES = 5 * 1_048_576;

	static final int MAX_LINES = 20_000;

	static final int MAX_ERRORS = 100;

	private static final char BOM = '\uFEFF';
	private static final char NO_BREAK_SPACE = '\u00A0';

	// How spreadsheet files start. ZIP (.xlsx, .ods): 'P' 'K' 0x03 0x04. Old Excel (.xls): D0 CF 11 E0
	private static final byte[] ZIP_START = { 'P', 'K', 0x03, 0x04 };
	private static final byte[] XLS_START = { (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0 };

	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
			.setDelimiter(';')
			// Kept, so the line numbers are right: blank lines are skipped here
			.setIgnoreEmptyLines(false)
			.get();

	private static final DateTimeFormatter BRAZILIAN_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
			.withResolverStyle(ResolverStyle.STRICT);

	// Digits with an optional comma or point: no thousands separator and no exponent
	private static final Pattern NUMBER = Pattern.compile("-?\\d+([.,]\\d+)?");

	// new BigDecimal(text) takes quadratic time: millions of digits would hold a CPU for a long while
	private static final int MAX_WEIGHT_LENGTH = 10;

	// What a mask adds to CPF, phone and CEP
	private static final Pattern MASK = Pattern.compile("[.\\-()\\s\\u00A0]");

	private static final Pattern ELEVEN_DIGITS = Pattern.compile("\\d{11}");

	// Positions in DonorCsvFormat.HEADER
	private static final int NAME = 0;
	private static final int CPF = 1;
	private static final int RG = 2;
	private static final int BIRTH_DATE = 3;
	private static final int GENDER = 4;
	private static final int BLOOD_TYPE = 5;
	private static final int WEIGHT = 6;
	private static final int MARITAL_STATUS = 7;
	private static final int PHONE = 8;
	private static final int STREET = 9;
	private static final int NUMBER_COLUMN = 10;
	private static final int COMPLEMENT = 11;
	private static final int NEIGHBORHOOD = 12;
	private static final int ZIP_CODE = 13;
	private static final int CITY = 14;
	private static final int STATE = 15;

	private final Validator validator;

	public DonorCsvReader(Validator validator) {
		this.validator = validator;
	}

	public List<DonorRequestDTO> read(InputStream input) throws IOException {
		byte[] content = input.readNBytes(MAX_BYTES + 1);
		if (content.length > MAX_BYTES) {
			throw new ImportFileTooLargeException();
		}
		// By the content, never by the name or the declared type
		if (startsWith(content, ZIP_START) || startsWith(content, XLS_START)) {
			throw new InvalidImportFileException(
					"Este arquivo é uma planilha, não um CSV. Salve como CSV codificado em UTF-8.");
		}
		String text = decode(content);
		checkSeparator(text);
		try (CSVParser parser = CSVParser.parse(new StringReader(text), FORMAT)) {
			return readRecords(parser);
		}
	}

	private static boolean startsWith(byte[] content, byte[] start) {
		return content.length >= start.length && Arrays.equals(content, 0, start.length, start, 0, start.length);
	}

	// Looked at before parsing: "Nome","CPF" would only fail as a badly quoted line
	private static void checkSeparator(String text) {
		String header = text.lines().filter(line -> !line.isBlank()).findFirst().orElse("");
		if (header.indexOf(';') < 0 && (header.indexOf(',') >= 0 || header.indexOf('\t') >= 0)) {
			throw new InvalidImportFileException("O separador do arquivo deve ser ponto e vírgula (;).");
		}
	}

	// Refuses bytes that are not UTF-8: new String(...) would silently put U+FFFD in someone's name
	private static String decode(byte[] content) {
		if (content.length == 0) {
			throw new InvalidImportFileException("O arquivo está vazio.");
		}
		try {
			String text = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(content))
					.toString();
			return !text.isEmpty() && text.charAt(0) == BOM ? text.substring(1) : text;
		} catch (CharacterCodingException e) {
			throw new InvalidImportFileException("O arquivo precisa estar em UTF-8.");
		}
	}

	private List<DonorRequestDTO> readRecords(CSVParser parser) {
		List<DonorRequestDTO> donors = new ArrayList<>();
		List<ImportLineError> errors = new ArrayList<>();
		Map<String, Long> firstLineOfCpf = new HashMap<>();
		Map<String, Integer> repetitions = new HashMap<>();
		int[] columns = null; // position in the file of each column of HEADER
		int width = 0;
		int lines = 0;
		Iterator<CSVRecord> records = parser.iterator();
		while (true) {
			// Read before the record: a value with line breaks takes several lines of the file
			long line = parser.getCurrentLineNumber() + 1;
			List<String> cells;
			try {
				if (!records.hasNext()) {
					break;
				}
				cells = records.next().stream().map(DonorCsvReader::trim).toList();
			} catch (UncheckedIOException e) {
				// Nothing can be read after this. The parser message is not used: it may quote the file
				errors.add(new ImportLineError(line, null, "Linha mal formada: confira as aspas."));
				break;
			}
			if (cells.stream().allMatch(String::isEmpty)) {
				continue;
			}
			if (columns == null) {
				columns = columnsOf(cells, line);
				width = cells.size();
				continue;
			}
			if (++lines > MAX_LINES) {
				throw new InvalidImportFileException(
						"O arquivo tem mais de " + MAX_LINES + " linhas de dados. Divida-o em arquivos menores.");
			}
			if (cells.size() != width) {
				errors.add(new ImportLineError(line, null,
						"A linha tem " + cells.size() + " colunas e o cabeçalho tem " + width + "."));
				continue;
			}
			DonorRequestDTO donor = readLine(cells, columns, line, errors);
			donors.add(donor);
			checkRepeatedCpf(donor.cpf(), line, firstLineOfCpf, repetitions, errors);
		}
		if (columns == null && errors.isEmpty()) {
			throw new InvalidImportFileException("O arquivo está vazio.");
		}
		if (!errors.isEmpty()) {
			throw refusal(errors);
		}
		return donors;
	}

	private static InvalidImportLinesException refusal(List<ImportLineError> errors) {
		errors.sort(Comparator.comparingLong(ImportLineError::line)
				.thenComparingInt(error -> Arrays.asList(DonorCsvFormat.HEADER).indexOf(error.column()))
				.thenComparing(ImportLineError::message));
		return new InvalidImportLinesException(List.copyOf(errors.subList(0, Math.min(MAX_ERRORS, errors.size()))),
				errors.size());
	}

	// Columns are found by name, in any order. A missing, unknown or repeated one refuses the file
	private static int[] columnsOf(List<String> header, long line) {
		List<String> expected = Arrays.asList(DonorCsvFormat.HEADER);
		int[] columns = new int[expected.size()];
		Arrays.fill(columns, -1);
		List<ImportLineError> errors = new ArrayList<>();
		for (int i = 0; i < header.size(); i++) {
			String name = header.get(i);
			int column = expected.indexOf(name);
			if (name.isEmpty()) {
				errors.add(new ImportLineError(line, null, "Há uma coluna sem nome no cabeçalho."));
			} else if (column < 0) {
				errors.add(new ImportLineError(line, name, "Coluna desconhecida: \"" + name + "\"."));
			} else if (columns[column] >= 0) {
				errors.add(new ImportLineError(line, name, "Coluna repetida: \"" + name + "\"."));
			} else {
				columns[column] = i;
			}
		}
		for (int column = 0; column < columns.length; column++) {
			if (columns[column] < 0) {
				String name = expected.get(column);
				errors.add(new ImportLineError(line, name, "Falta a coluna \"" + name + "\"."));
			}
		}
		if (!errors.isEmpty()) {
			throw new InvalidImportLinesException(
					List.copyOf(errors.subList(0, Math.min(MAX_ERRORS, errors.size()))), errors.size());
		}
		return columns;
	}

	// Each error names two lines only: with every line in the message, a file of one repeated CPF
	// would build an enormous answer
	private static void checkRepeatedCpf(String cpf, long line, Map<String, Long> firstLineOfCpf,
			Map<String, Integer> repetitions, List<ImportLineError> errors) {
		if (cpf == null || !ELEVEN_DIGITS.matcher(cpf).matches()) {
			return;
		}
		Long first = firstLineOfCpf.putIfAbsent(cpf, line);
		if (first == null) {
			return;
		}
		String message = "CPF repetido no arquivo (linhas " + first + " e " + line + ").";
		if (repetitions.merge(cpf, 1, Integer::sum) == 1) {
			errors.add(new ImportLineError(first, DonorCsvFormat.HEADER[CPF], message));
		}
		errors.add(new ImportLineError(line, DonorCsvFormat.HEADER[CPF], message));
	}

	/** One line being read: the cells by column of HEADER and the columns already refused. */
	private static final class Line {

		private final long number;
		private final String[] values = new String[DonorCsvFormat.HEADER.length];
		private final boolean[] refused = new boolean[DonorCsvFormat.HEADER.length];
		private final List<ImportLineError> errors;

		private Line(long number, List<ImportLineError> errors) {
			this.number = number;
			this.errors = errors;
		}

		private void refuse(int column, String message) {
			refused[column] = true;
			errors.add(new ImportLineError(number, DonorCsvFormat.HEADER[column], message));
		}
	}

	private DonorRequestDTO readLine(List<String> cells, int[] columns, long number, List<ImportLineError> errors) {
		Line line = new Line(number, errors);
		boolean hasAddress = false;
		for (int column = 0; column < columns.length; column++) {
			String cell = cells.get(columns[column]);
			if (cell.isEmpty()) {
				continue;
			}
			hasAddress |= column >= STREET;
			// PostgreSQL does not store this character
			if (cell.indexOf('\0') >= 0) {
				line.refuse(column, "A célula contém um caractere inválido.");
			} else {
				line.values[column] = DonorCsvFormat.unprotect(cell);
			}
		}
		String[] values = line.values;
		AddressRequestDTO address = hasAddress
				? new AddressRequestDTO(values[STREET], values[NUMBER_COLUMN], values[COMPLEMENT],
						values[NEIGHBORHOOD], unmask(values[ZIP_CODE]), values[CITY], state(line))
				: null;
		DonorRequestDTO donor = new DonorRequestDTO(values[NAME], unmask(values[CPF]), values[RG], date(line),
				gender(line), maritalStatus(line), bloodType(line), unmask(values[PHONE]), weight(line), address);
		validate(donor, line);
		return donor;
	}

	private void validate(DonorRequestDTO donor, Line line) {
		for (ConstraintViolation<DonorRequestDTO> violation : validator.validate(donor)) {
			int column = Arrays.asList(DonorCsvFormat.FIELDS).indexOf(violation.getPropertyPath().toString());
			// A value that could not even be read is null here: "it is required" would be wrong
			if (!line.refused[column]) {
				line.errors.add(new ImportLineError(line.number, DonorCsvFormat.HEADER[column], violation.getMessage()));
			}
		}
	}

	private static LocalDate date(Line line) {
		String value = line.values[BIRTH_DATE];
		if (value == null) {
			return null;
		}
		try {
			return value.indexOf('/') >= 0 ? LocalDate.parse(value, BRAZILIAN_DATE) : LocalDate.parse(value);
		} catch (DateTimeParseException e) {
			line.refuse(BIRTH_DATE, "Data inválida. Use dd/mm/aaaa.");
			return null;
		}
	}

	private static BigDecimal weight(Line line) {
		String value = line.values[WEIGHT];
		if (value == null) {
			return null;
		}
		if (value.length() > MAX_WEIGHT_LENGTH || !NUMBER.matcher(value).matches()) {
			line.refuse(WEIGHT, "Peso inválido. Use um número como 70,5.");
			return null;
		}
		return new BigDecimal(value.replace(',', '.'));
	}

	private static String gender(Line line) {
		return code(line, GENDER, Gender.values(), Gender::getId, Gender::getDescription, Gender::fromId);
	}

	private static String maritalStatus(Line line) {
		return code(line, MARITAL_STATUS, MaritalStatus.values(), MaritalStatus::getId,
				MaritalStatus::getDescription, MaritalStatus::fromId);
	}

	private static String bloodType(Line line) {
		return code(line, BLOOD_TYPE, BloodType.values(), BloodType::getId, BloodType::getDescription,
				BloodType::fromId);
	}

	// Only the two letters: the state is not accepted by its name
	private static String state(Line line) {
		return code(line, STATE, State.values(), State::getId, State::getId, State::fromId);
	}

	// The code of a list from its code or description, ignoring case; then the strict fromId of the API
	private static <E> String code(Line line, int column, E[] options, Function<E, String> id,
			Function<E, String> description, Function<String, E> fromId) {
		String value = line.values[column];
		if (value == null) {
			return null;
		}
		String code = Arrays.stream(options)
				.filter(option -> id.apply(option).equalsIgnoreCase(value)
						|| description.apply(option).equalsIgnoreCase(value))
				.map(id)
				.findFirst()
				.orElse(value);
		try {
			fromId.apply(code);
			return code;
		} catch (InvalidEnumValueException e) {
			line.refuse(column, e.getMessage());
			return null;
		}
	}

	private static String unmask(String value) {
		return value == null ? null : MASK.matcher(value).replaceAll("");
	}

	// String.strip() leaves the no-break space, common in values pasted into a spreadsheet
	private static String trim(String value) {
		int start = 0;
		int end = value.length();
		while (start < end && isSpace(value.charAt(start))) {
			start++;
		}
		while (end > start && isSpace(value.charAt(end - 1))) {
			end--;
		}
		return value.substring(start, end);
	}

	private static boolean isSpace(char c) {
		return Character.isWhitespace(c) || c == NO_BREAK_SPACE;
	}
}
