package com.santosediego.donorregistry.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** Reads an exported file back with a CSV parser, the way another program would. */
public final class CsvFiles {

	/** The byte order mark, the first character of the file. */
	public static final String BOM = "\uFEFF";

	public static final String HEADER_LINE = "\"Nome\";\"CPF\";\"RG\";\"Data de nascimento\";\"Gênero\";"
			+ "\"Tipo sanguíneo\";\"Peso (kg)\";\"Estado civil\";\"Telefone\";\"Logradouro\";\"Número\";"
			+ "\"Complemento\";\"Bairro\";\"CEP\";\"Cidade\";\"UF\"\r\n";

	private CsvFiles() {
	}

	/** The donor lines (the header is read and not returned). Values by column name: record.get("Nome"). */
	public static List<CSVRecord> donorLines(String file) throws IOException {
		assertThat(file).as("the file starts with the BOM and the header").startsWith(BOM + HEADER_LINE);
		CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(';').setHeader().setSkipHeaderRecord(true).get();
		try (CSVParser parser = CSVParser.parse(new StringReader(file.substring(BOM.length())), format)) {
			return parser.getRecords();
		}
	}
}
