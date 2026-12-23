package com.santosediego.donorregistry.auth.config;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrustedProxyConfigTest {

	@ParameterizedTest
	@ValueSource(strings = { ".*", "10.0.0.0/8", "proxy.exemplo", "127.0.0.1,*" })
	@DisplayName("Dado APP_TRUSTED_PROXIES que não é lista de endereços, quando configura, então falha ao subir")
	void anythingButAddressesStopsTheStartup(String configured) {
		// Arrange
		TrustedProxyConfig config = new TrustedProxyConfig();

		// Act
		var thrown = org.assertj.core.api.Assertions.catchThrowable(() -> config.trustedProxies(configured));

		// Assert
		org.assertj.core.api.Assertions.assertThat(thrown).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("APP_TRUSTED_PROXIES");
	}
}
