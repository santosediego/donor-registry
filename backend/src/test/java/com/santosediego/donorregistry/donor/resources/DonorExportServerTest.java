package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.CsvFiles.donorLines;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.longThat;
import static org.mockito.Mockito.doThrow;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.LoginServerTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

/**
 * The export through a real server: only it shows what the client receives when the export fails
 * after part of the file is gone. 501 donors over the seeds, so there is a second page.
 */
@ExtendWith(OutputCaptureExtension.class)
class DonorExportServerTest extends LoginServerTestSupport {

	@MockitoSpyBean
	private DonorRepository donors;

	private List<Donor> created;
	private long seeds;

	@BeforeEach
	void saveMoreThanOnePage() {
		seeds = donors.count();
		List<Donor> extra = new ArrayList<>();
		for (int i = 0; i < 501; i++) {
			Donor donor = new Donor();
			donor.setName("Doador Do Servidor " + i);
			donor.setCpf(TestCpf.next());
			donor.setBirthDate(LocalDate.of(1985, 3, 10));
			donor.setGender("M");
			donor.setPhone("21987654321");
			extra.add(donor);
		}
		created = donors.saveAll(extra);
	}

	@AfterEach
	void deleteThem() {
		donors.deleteAll(created);
	}

	private String cookie() throws Exception {
		return cookieOf(httpLogin(password));
	}

	@Test
	@DisplayName("Dado o banco falhando na segunda página, quando baixa o arquivo, então a conexão é cortada e o download falha")
	void failureInTheMiddleBreaksTheDownload(CapturedOutput output) throws Exception {
		// Arrange
		String cookie = cookie();
		doThrow(new DataAccessResourceFailureException("database down")).when(donors)
				.findExportPage(longThat(lastId -> lastId > 0), any());

		// Act and Assert
		assertThatThrownBy(() -> httpGet("/donors/export", cookie)).isInstanceOf(IOException.class);
		assertThat(output.getAll())
				.contains("Donor export failed after 500 donors (DataAccessResourceFailureException)")
				.doesNotContain("Doador Do Servidor");
	}

	@Test
	@DisplayName("Dado um download sem falha, quando termina, então o arquivo chega completo")
	void completeDownloadHasEveryDonor() throws Exception {
		// Arrange
		String cookie = cookie();

		// Act
		HttpResponse<String> response = httpGet("/donors/export", cookie);

		// Assert
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(donorLines(response.body())).hasSize((int) seeds + 501);
	}
}
