package com.santosediego.donorregistry.auth.config;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.catalina.valves.RemoteIpValve;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Behind a reverse proxy every request comes from the proxy. APP_TRUSTED_PROXIES lists the proxy
 * addresses: only from them is X-Forwarded-For believed. Without it the header is ignored.
 */
@Configuration(proxyBeanMethods = false)
public class TrustedProxyConfig {

	@Bean
	WebServerFactoryCustomizer<TomcatServletWebServerFactory> trustedProxies(
			@Value("${app.trusted-proxies}") String configured) {
		String pattern = addressPattern(configured); // read now: an invalid value stops the startup
		return factory -> {
			if (pattern != null) {
				RemoteIpValve valve = new RemoteIpValve();
				// Replaces the Tomcat default, which trusts every private network
				valve.setInternalProxies(pattern);
				valve.setRemoteIpHeader("X-Forwarded-For");
				valve.setProtocolHeader("X-Forwarded-Proto");
				factory.addEngineValves(valve);
			}
		};
	}

	// A regular expression that matches exactly the listed addresses, or null when there is none
	private static String addressPattern(String configured) {
		List<String> alternatives = new ArrayList<>();
		for (String item : configured.split(",")) {
			String address = item.strip();
			if (address.isEmpty()) {
				continue;
			}
			InetAddress parsed;
			try {
				parsed = InetAddress.ofLiteral(address);
			} catch (IllegalArgumentException e) {
				throw new IllegalStateException(
						"APP_TRUSTED_PROXIES inválido: use endereços IP separados por vírgula.");
			}
			// Tomcat may report an IPv6 address in the long form
			alternatives.add(Pattern.quote(address));
			alternatives.add(Pattern.quote(parsed.getHostAddress()));
		}
		return alternatives.isEmpty() ? null : String.join("|", alternatives);
	}
}
