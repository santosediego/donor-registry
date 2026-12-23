package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.DonorRequests.minimalBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/**
 * Part 15: no personal data (CPF, name, RG, search text) in the log of the application, in a flow that
 * touches the paths where a value could leak: create, search, duplicate, race on the unique constraint,
 * malformed JSON with a CPF. The output of the whole test (Spring, Hibernate, Tomcat and our own logs) is
 * what is searched.
 *
 * It does NOT reach the nginx or the PostgreSQL server logs: those are configuration, proved by the
 * scripts of the Part 15 (docs/PLANO.md). The spy on the repository (as in DonorResourceCpfRaceTest)
 * makes the prior check "blind", so the constraint of the database is the one that answers, and the
 * H2 error message carries the CPF.
 */
@MockitoSpyBean(types = DonorRepository.class)
class DonorLogPrivacyTest extends ApiTestSupport {

	private static final String NAME = "Zqxmarker Nome Que Nao Vai Ao Log";
	private static final String RG = "ZQXRG7391";

	@Autowired
	DonorLogPrivacyTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class) // on the method: on the class, the capture is shared by all tests
	@DisplayName("Dado que a checagem prévia não enxerga o duplicado, quando o banco recusa o CPF repetido, então o log não traz CPF, nome nem RG")
	void constraintErrorOfTheDatabaseKeepsValuesOutOfTheLog(CapturedOutput output) throws Exception {
		// Arrange
		String cpf = TestCpf.next();
		Donor existing = newDonor(cpf, NAME);
		existing.setRg(RG);
		repository.save(existing);
		doReturn(false).when(repository).existsByCpf(cpf);
		Map<String, Object> body = minimalBody();
		body.put("cpf", cpf);
		body.put("name", NAME);
		body.put("rg", RG);

		// Act
		mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(body)))
				.andExpect(status().isConflict());

		// Assert
		assertThat(output.getAll()).doesNotContain(cpf).doesNotContain(NAME).doesNotContain(RG);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class) // on the method: on the class, the capture is shared by all tests
	@DisplayName("Dado um doador com CPF, nome e RG conhecidos, quando crio, busco por cada um, duplico, edito com CPF alheio e envio JSON quebrado, então nenhum desses valores aparece no log")
	void fullFlowKeepsValuesOutOfTheLog(CapturedOutput output) throws Exception {
		// Arrange
		String cpf = TestCpf.next();
		String otherCpf = TestCpf.next();
		Map<String, Object> body = minimalBody();
		body.put("cpf", cpf);
		body.put("name", NAME);
		body.put("rg", RG);
		Map<String, Object> other = minimalBody();
		other.put("cpf", otherCpf);

		// Act
		mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(body)))
				.andExpect(status().isCreated());
		for (String search : new String[] { cpf, NAME, RG }) {
			mockMvc.perform(get("/donors").param("search", search)).andExpect(status().isOk());
			mockMvc.perform(get("/donors/ids").param("search", search)).andExpect(status().isOk());
		}
		mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(body)))
				.andExpect(status().isConflict());
		long firstId = repository.findAll().stream().filter(d -> cpf.equals(d.getCpf())).findFirst().orElseThrow()
				.getId();
		mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(other)))
				.andExpect(status().isCreated());
		mockMvc.perform(put("/donors/" + firstId).contentType(MediaType.APPLICATION_JSON).content(json(other)))
				.andExpect(status().isConflict());
		mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"" + NAME + "\",\"cpf\":\"" + cpf + "\",\"rg\":\"" + RG + "\""))
				.andExpect(status().isBadRequest());

		// Assert
		assertThat(output.getAll()).doesNotContain(cpf).doesNotContain(otherCpf).doesNotContain(NAME)
				.doesNotContain(RG);
	}
}
