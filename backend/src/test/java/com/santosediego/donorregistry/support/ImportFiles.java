package com.santosediego.donorregistry.support;

import static com.santosediego.donorregistry.support.CsvFiles.BOM;
import static com.santosediego.donorregistry.support.CsvFiles.HEADER_LINE;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds CSV files for the import tests, in the format of the export. All data is fictitious. */
public final class ImportFiles {

	private ImportFiles() {
	}

	/** A valid line with the required columns only. The test changes what it needs: line.put("UF", "mg"). */
	public static Map<String, String> line(String cpf) {
		Map<String, String> line = new LinkedHashMap<>();
		for (String column : List.of("Nome", "CPF", "RG", "Data de nascimento", "Gênero", "Tipo sanguíneo",
				"Peso (kg)", "Estado civil", "Telefone", "Logradouro", "Número", "Complemento", "Bairro", "CEP",
				"Cidade", "UF")) {
			line.put(column, "");
		}
		line.put("Nome", "Fox Mulder");
		line.put("CPF", cpf);
		line.put("Data de nascimento", "10/03/1985");
		line.put("Gênero", "Masculino");
		line.put("Telefone", "21987654321");
		return line;
	}

	public static Map<String, String> withAddress(Map<String, String> line) {
		line.put("Logradouro", "Rua Um");
		line.put("Número", "10");
		line.put("Bairro", "Jardim");
		line.put("CEP", "01310100");
		line.put("Cidade", "São Paulo");
		line.put("UF", "SP");
		return line;
	}

	/** One CSV record, every value between quotes, ending with CRLF. */
	public static String record(String... values) {
		return Arrays.stream(values).map(value -> "\"" + value.replace("\"", "\"\"") + "\"")
				.collect(Collectors.joining(";")) + "\r\n";
	}

	@SafeVarargs
	public static String file(Map<String, String>... lines) {
		return file(List.of(lines));
	}

	/** BOM, header and the lines, like an exported file. */
	public static String file(List<Map<String, String>> lines) {
		StringBuilder text = new StringBuilder(BOM).append(HEADER_LINE);
		lines.forEach(line -> text.append(record(line.values().toArray(String[]::new))));
		return text.toString();
	}

	public static byte[] utf8(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}
}
