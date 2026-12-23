package com.santosediego.donorregistry.donor.entities.enums;

import java.util.Arrays;

import com.santosediego.donorregistry.donor.services.exceptions.InvalidEnumValueException;

public enum State {

	AC("AC", "Acre"),
	AL("AL", "Alagoas"),
	AM("AM", "Amazonas"),
	AP("AP", "Amapá"),
	BA("BA", "Bahia"),
	CE("CE", "Ceará"),
	DF("DF", "Distrito Federal"),
	ES("ES", "Espírito Santo"),
	GO("GO", "Goiás"),
	MA("MA", "Maranhão"),
	MG("MG", "Minas Gerais"),
	MS("MS", "Mato Grosso do Sul"),
	MT("MT", "Mato Grosso"),
	PA("PA", "Pará"),
	PB("PB", "Paraíba"),
	PE("PE", "Pernambuco"),
	PI("PI", "Piauí"),
	PR("PR", "Paraná"),
	RJ("RJ", "Rio de Janeiro"),
	RN("RN", "Rio Grande do Norte"),
	RO("RO", "Rondônia"),
	RR("RR", "Roraima"),
	RS("RS", "Rio Grande do Sul"),
	SC("SC", "Santa Catarina"),
	SE("SE", "Sergipe"),
	SP("SP", "São Paulo"),
	TO("TO", "Tocantins");

	private final String id;
	private final String description;

	State(String id, String description) {
		this.id = id;
		this.description = description;
	}

	public String getId() {
		return id;
	}

	public String getDescription() {
		return description;
	}

	public static State fromId(String id) {
		if (id == null) {
			return null;
		}
		for (State value : values()) {
			if (value.id.equals(id)) {
				return value;
			}
		}
		throw new InvalidEnumValueException("estado", id,
				Arrays.stream(values()).map(State::getId).toList());
	}
}
