package com.santosediego.donorregistry.donor.services;

import static com.santosediego.donorregistry.support.CsvFiles.BOM;
import static com.santosediego.donorregistry.support.CsvFiles.HEADER_LINE;
import static com.santosediego.donorregistry.support.ImportFiles.file;
import static com.santosediego.donorregistry.support.ImportFiles.line;
import static com.santosediego.donorregistry.support.ImportFiles.record;
import static com.santosediego.donorregistry.support.ImportFiles.utf8;
import static com.santosediego.donorregistry.support.ImportFiles.withAddress;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.donor.dto.DonorRequestDTO;
import com.santosediego.donorregistry.donor.dto.ImportLineError;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportFileException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportLinesException;
import com.santosediego.donorregistry.support.TestCpf;

import jakarta.validation.Validation;

/** The CSV reader alone: no Spring and no database. */
class DonorCsvReaderTest {

	private static final DonorCsvReader READER = new DonorCsvReader(
			Validation.buildDefaultValidatorFactory().getValidator());

	private static List<DonorRequestDTO> read(byte[] content) throws IOException {
		return READER.read(new ByteArrayInputStream(content));
	}

	private static List<DonorRequestDTO> read(String text) throws IOException {
		return read(utf8(text));
	}

	private static InvalidImportLinesException refusedLines(String text) {
		return catchThrowableOfType(InvalidImportLinesException.class, () -> read(text));
	}

	private static String refusedFile(byte[] content) {
		return catchThrowableOfType(InvalidImportFileException.class, () -> read(content)).getMessage();
	}

	@Test
	@DisplayName("I-6: Dado valores como uma planilha os deixa, quando lê, então vira o mesmo que a API receberia")
	void acceptsWhatASpreadsheetDoesToValues() throws IOException {
		// Arrange: \u00A0 is the no-break space, common in values pasted into a spreadsheet
		Map<String, String> messy = withAddress(line("390.533.447-05"));
		messy.put("Nome", "\u00A0 Dana Scully \u00A0");
		messy.put("UF", " mg ");
		messy.put("Gênero", "feminino");
		messy.put("Tipo sanguíneo", "falso o-");
		messy.put("Estado civil", "UNIÃO ESTÁVEL");
		messy.put("Telefone", "(34) 99999-0000");
		messy.put("CEP", "01310-100");
		messy.put("Peso (kg)", "70.5");
		messy.put("Data de nascimento", "1995-05-15");
		Map<String, String> codes = line("52998224725");
		codes.put("Gênero", "m");
		codes.put("Tipo sanguíneo", "ab+");
		codes.put("Estado civil", "sol");
		codes.put("Peso (kg)", "70,5");
		codes.put("Data de nascimento", "15/05/1995");
		// Lines left by deleted rows are ignored, and \n alone ends a line too
		String text = file(messy) + ";;;;;;;;;;;;;;;\n\r\n" + record(codes.values().toArray(String[]::new)) + "\n\n";

		// Act
		List<DonorRequestDTO> donors = read(text);

		// Assert
		assertThat(donors).hasSize(2);
		DonorRequestDTO first = donors.getFirst();
		assertThat(first.name()).isEqualTo("Dana Scully");
		assertThat(first.cpf()).isEqualTo("39053344705");
		assertThat(first.gender()).isEqualTo("F");
		assertThat(first.bloodType()).isEqualTo("FO-");
		assertThat(first.maritalStatus()).isEqualTo("UNI");
		assertThat(first.phone()).isEqualTo("34999990000");
		assertThat(first.weight()).isEqualTo(new BigDecimal("70.5"));
		assertThat(first.birthDate()).isEqualTo(LocalDate.of(1995, 5, 15));
		assertThat(first.address().state()).isEqualTo("MG");
		assertThat(first.address().zipCode()).isEqualTo("01310100");
		DonorRequestDTO second = donors.getLast();
		assertThat(List.of(second.gender(), second.bloodType(), second.maritalStatus())).containsExactly("M", "AB+",
				"SOL");
		assertThat(second.weight()).isEqualTo(new BigDecimal("70.5"));
		assertThat(second.birthDate()).isEqualTo(LocalDate.of(1995, 5, 15));
	}

	@Test
	@DisplayName("I-5: Dado vários valores ruins, quando lê, então recusa com a linha física, a coluna e a mensagem de cada um")
	void refusesBadValuesNamingLineAndColumn() {
		// Arrange
		Map<String, String> twoLines = withAddress(line(TestCpf.next()));
		twoLines.put("Complemento", "linha 1\r\nlinha 2"); // takes lines 2 and 3 of the file
		Map<String, String> date = line(TestCpf.next());
		date.put("Data de nascimento", "31/02/1995");
		Map<String, String> state = withAddress(line(TestCpf.next()));
		state.put("UF", "Minas Gerais");
		Map<String, String> weight = line(TestCpf.next());
		weight.put("Peso (kg)", "1.000,5");
		Map<String, String> several = line("7447"); // the zeros Excel dropped are not guessed
		several.put("Gênero", "homem");
		Map<String, String> nul = line(TestCpf.next());
		nul.put("Nome", "Fox\u0000Mulder");
		// 11 characters, one over the limit: without the cut it would be read as a valid 70
		Map<String, String> longWeight = line(TestCpf.next());
		longWeight.put("Peso (kg)", "00000000070");

		// Act
		InvalidImportLinesException refused = refusedLines(file(twoLines, date, state, weight, several, nul, longWeight));

		// Assert
		assertThat(refused.getTotal()).isEqualTo(8);
		assertThat(refused.getErrors()).extracting(ImportLineError::line, ImportLineError::column,
				ImportLineError::message).containsExactly(
						tuple(4L, "Data de nascimento", "Data inválida. Use dd/mm/aaaa."),
						tuple(5L, "UF", "Valor inválido para estado: 'Minas Gerais'. Valores aceitos: "
								+ "AC, AL, AM, AP, BA, CE, DF, ES, GO, MA, MG, MS, MT, PA, PB, PE, PI, PR, RJ, RN, "
								+ "RO, RR, RS, SC, SE, SP, TO."),
						tuple(6L, "Peso (kg)", "Peso inválido. Use um número como 70,5."),
						tuple(7L, "CPF", "CPF inválido."),
						tuple(7L, "CPF", "O CPF deve conter 11 números."),
						tuple(7L, "Gênero", "Valor inválido para gênero: 'homem'. Valores aceitos: M, F, OT."),
						tuple(8L, "Nome", "A célula contém um caractere inválido."),
						tuple(9L, "Peso (kg)", "Peso inválido. Use um número como 70,5."));
	}

	@Test
	@DisplayName("I-7: Dado células vazias, quando lê, então viram nulo; endereço vazio não existe e pela metade é cobrado")
	void emptyCellsAreAbsentAndAHalfAddressIsRefused() throws IOException {
		// Arrange
		Map<String, String> half = line(TestCpf.next());
		half.put("Cidade", "São Paulo");

		// Act
		DonorRequestDTO donor = read(file(line(TestCpf.next()))).getFirst();
		InvalidImportLinesException refused = refusedLines(file(half));

		// Assert
		assertThat(donor.weight()).isNull();
		assertThat(donor.rg()).isNull();
		assertThat(donor.maritalStatus()).isNull();
		assertThat(donor.bloodType()).isNull();
		assertThat(donor.address()).isNull();
		assertThat(refused.getErrors()).extracting(ImportLineError::column)
				.containsExactly("Logradouro", "Número", "Bairro", "CEP", "UF");
	}

	@Test
	@DisplayName("I-8: Dado o apóstrofo de proteção, quando lê, então sai exatamente um, e só antes de caractere perigoso")
	void removesExactlyOneProtectionApostrophe() throws IOException {
		// Arrange
		Map<String, String> protectedValues = withAddress(line(TestCpf.next()));
		protectedValues.put("Nome", "'=1+1");
		protectedValues.put("RG", "''=1+1");
		protectedValues.put("Logradouro", "'abc");
		protectedValues.put("Número", "'-1");

		// Act
		DonorRequestDTO donor = read(file(protectedValues)).getFirst();

		// Assert
		assertThat(donor.name()).isEqualTo("=1+1");
		assertThat(donor.rg()).isEqualTo("'=1+1");
		assertThat(donor.address().street()).isEqualTo("'abc");
		assertThat(donor.address().number()).isEqualTo("-1");
	}

	@Test
	@DisplayName("I-9: Dado o arquivo com BOM, sem BOM e em Windows-1252, quando lê, então os dois primeiros são iguais e o último é recusado")
	void readsUtf8WithOrWithoutBomAndRefusesOtherEncodings() throws IOException {
		// Arrange
		Map<String, String> accented = line(TestCpf.next());
		accented.put("Nome", "João");
		String withBom = file(accented);
		String withoutBom = withBom.substring(BOM.length());
		// In Windows-1252 the "a with tilde" is the single byte 0xE3, which is not valid UTF-8
		byte[] windows = withoutBom.getBytes(Charset.forName("windows-1252"));

		// Act
		List<DonorRequestDTO> fromBom = read(withBom);
		List<DonorRequestDTO> fromNoBom = read(withoutBom);
		String message = refusedFile(windows);

		// Assert
		assertThat(fromBom).extracting(DonorRequestDTO::name).containsExactly("João");
		assertThat(fromNoBom).isEqualTo(fromBom);
		assertThat(message).isEqualTo("O arquivo precisa estar em UTF-8.");
	}

	@Test
	@DisplayName("Dado uma planilha ou outro separador, quando lê, então a mensagem diz o que há de errado, pelo conteúdo")
	void namesTheWrongFileByItsContent() {
		// Arrange
		// .xlsx and .ods are ZIP files: 0x50 'P', 0x4B 'K', 0x03 0x04 = "a file entry starts here"
		byte[] zip = { 0x50, 0x4B, 0x03, 0x04, 0x14, 0x00 };
		// .xls is an OLE2 file: D0 CF 11 E0 (read aloud "DOCFILE0") is its signature
		byte[] xls = { (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1 };
		String commas = HEADER_LINE.replace(';', ',');
		String tabs = HEADER_LINE.replace("\"", "").replace(';', '\t');

		// Act
		List<String> spreadsheets = List.of(refusedFile(zip), refusedFile(xls));
		List<String> separators = List.of(refusedFile(utf8(commas)), refusedFile(utf8(tabs)));

		// Assert
		assertThat(spreadsheets)
				.containsOnly("Este arquivo é uma planilha, não um CSV. Salve como CSV codificado em UTF-8.");
		assertThat(separators).containsOnly("O separador do arquivo deve ser ponto e vírgula (;).");
	}

	@Test
	@DisplayName("I-10: Dado o cabeçalho, quando as colunas trocam de ordem aceita; quando falta, sobra ou repete, recusa com os nomes")
	void findsColumnsByName() throws IOException {
		// Arrange
		List<String> names = new ArrayList<>(line("1").keySet());
		List<String> values = new ArrayList<>(line(TestCpf.next()).values());
		java.util.Collections.reverse(names);
		java.util.Collections.reverse(values);
		String reordered = record(names.toArray(String[]::new)) + record(values.toArray(String[]::new));
		String wrong = HEADER_LINE.replace("\"RG\"", "\"Apelido\"").replace("\"UF\"", "\"Cidade\"");

		// Act
		List<DonorRequestDTO> donors = read(reordered);
		InvalidImportLinesException refused = refusedLines(wrong);

		// Assert
		assertThat(donors).extracting(DonorRequestDTO::name).containsExactly("Fox Mulder");
		assertThat(refused.getErrors()).extracting(ImportLineError::line, ImportLineError::message).containsExactly(
				tuple(1L, "Coluna desconhecida: \"Apelido\"."),
				tuple(1L, "Coluna repetida: \"Cidade\"."),
				tuple(1L, "Falta a coluna \"RG\"."),
				tuple(1L, "Falta a coluna \"UF\"."));
	}

	@Test
	@DisplayName("I-14: Dado um arquivo malformado, quando lê, então recusa com o erro da linha, sem exceção inesperada")
	void refusesMalformedFiles() {
		// Arrange
		String valid = file(line(TestCpf.next()));

		// Act
		InvalidImportLinesException columns = refusedLines(valid + "\"a\";\"b\"\r\n"
				+ record(line(TestCpf.next()).values().toArray(String[]::new)).replace("\r\n", ";\"a mais\"\r\n"));
		InvalidImportLinesException openQuote = refusedLines(valid + "\"sem fechar;;;\r\n");
		InvalidImportLinesException afterQuote = refusedLines(valid + "\"abc\"def;\"b\"\r\n");
		String onlyBlank = refusedFile(utf8("\r\n\r\n"));

		// Assert
		assertThat(columns.getErrors()).extracting(ImportLineError::line, ImportLineError::message).containsExactly(
				tuple(3L, "A linha tem 2 colunas e o cabeçalho tem 16."),
				tuple(4L, "A linha tem 17 colunas e o cabeçalho tem 16."));
		assertThat(openQuote.getErrors()).extracting(ImportLineError::line, ImportLineError::message)
				.containsExactly(tuple(3L, "Linha mal formada: confira as aspas."));
		assertThat(afterQuote.getErrors()).extracting(ImportLineError::line, ImportLineError::message)
				.containsExactly(tuple(3L, "Linha mal formada: confira as aspas."));
		assertThat(onlyBlank).isEqualTo("O arquivo está vazio.");
	}

	@Test
	@DisplayName("I-11: Dado 20 000 linhas de dados, quando lê, então aceita; com 20 001, recusa o arquivo")
	void acceptsTwentyThousandLinesAndNotOneMore() throws IOException {
		// Arrange
		List<Map<String, String>> lines = new ArrayList<>();
		for (int i = 0; i < 20_000; i++) {
			lines.add(line(TestCpf.next()));
		}
		String atTheLimit = file(lines);
		lines.add(line(TestCpf.next()));
		byte[] oneMore = utf8(file(lines));

		// Act
		List<DonorRequestDTO> donors = read(atTheLimit);
		String message = refusedFile(oneMore);

		// Assert
		assertThat(donors).hasSize(20_000);
		assertThat(message).isEqualTo("O arquivo tem mais de 20000 linhas de dados. Divida-o em arquivos menores.");
	}

	@Test
	@DisplayName("I-5: Dado mais de 100 erros, quando lê, então devolve os 100 primeiros e o total real")
	void keepsTheFirstHundredErrorsAndCountsAll() {
		// Arrange
		List<Map<String, String>> lines = new ArrayList<>();
		for (int i = 0; i < 150; i++) {
			Map<String, String> noName = line(TestCpf.next());
			noName.put("Nome", "");
			lines.add(noName);
		}

		// Act
		InvalidImportLinesException refused = refusedLines(file(lines));

		// Assert
		assertThat(refused.getTotal()).isEqualTo(150);
		assertThat(refused.getErrors()).hasSize(100);
		assertThat(refused.getErrors().getFirst().line()).isEqualTo(2);
		assertThat(refused.getErrors().getLast().line()).isEqualTo(101);
	}
}
