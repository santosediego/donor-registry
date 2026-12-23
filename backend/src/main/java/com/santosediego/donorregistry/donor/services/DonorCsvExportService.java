package com.santosediego.donorregistry.donor.services;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.QuoteMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

import com.santosediego.donorregistry.donor.dto.DonorExportDTO;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.donor.services.exceptions.ExportInterruptedException;

/**
 * Writes every donor as CSV into a stream: no file on disk and no state kept in the service.
 * No transaction around the whole export on purpose: each page is one short query, and a slow
 * download does not hold a database connection.
 */
@Service
public class DonorCsvExportService {

	/** Where the file goes. Opened only after the first page was read. */
	@FunctionalInterface
	public interface Destination {
		OutputStream open() throws IOException;
	}

	private static final Logger LOG = LoggerFactory.getLogger(DonorCsvExportService.class);

	private static final int PAGE_SIZE = 500;

	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
			.setDelimiter(';')
			.setQuoteMode(QuoteMode.ALL)
			.setRecordSeparator("\r\n")
			.get();

	// Without it Excel reads the UTF-8 file with the wrong charset and breaks the accents
	private static final char BOM = '\uFEFF';

	private final DonorRepository repository;

	public DonorCsvExportService(DonorRepository repository) {
		this.repository = repository;
	}

	public void export(Destination destination) {
		// Before opening the destination: if the database is down, the answer is still a normal error
		List<DonorExportDTO> page = repository.findExportPage(0L, Limit.of(PAGE_SIZE));
		int count = 0;
		try {
			// Not closed: the stream belongs to the caller. Each page is flushed
			Writer writer = new OutputStreamWriter(destination.open(), StandardCharsets.UTF_8);
			writer.write(BOM);
			CSVPrinter printer = new CSVPrinter(writer, FORMAT);
			printer.printRecord((Object[]) DonorCsvFormat.HEADER);
			while (true) {
				for (DonorExportDTO donor : page) {
					printer.printRecord(DonorCsvFormat.cells(donor));
				}
				printer.flush();
				count += page.size();
				if (page.size() < PAGE_SIZE) {
					break;
				}
				// By key, not by offset: a donor deleted meanwhile does not make another one be skipped
				page = repository.findExportPage(page.getLast().id(), Limit.of(PAGE_SIZE));
			}
		} catch (IOException | RuntimeException e) {
			// Only the type: an exception message could quote values of a row
			LOG.warn("Donor export failed after {} donors ({})", count, e.getClass().getSimpleName());
			throw new ExportInterruptedException();
		}
		LOG.info("Donors exported (count={})", count);
	}
}
