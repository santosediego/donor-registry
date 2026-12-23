package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClientAddressTest {

	@ParameterizedTest
	@CsvSource({ "192.0.2.7, 192.0.2.7", "2001:db8:1:2:3:4:5:6, 2001:0db8:0001:0002::/64",
			"2001:db8:1:2::, 2001:0db8:0001:0002::/64", "::ffff:192.0.2.7, 192.0.2.7", "localhost, unknown",
			"nao é endereço, unknown" })
	@DisplayName("Dado um endereço de origem, quando vira chave do limite, então IPv4 fica inteiro, IPv6 vira /64 e o resto é desconhecido")
	void addressKey(String address, String expected) {
		// Arrange
		String remoteAddress = address;

		// Act
		String key = ClientAddress.key(remoteAddress);

		// Assert
		assertThat(key).isEqualTo(expected);
	}
}
