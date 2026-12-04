package com.santosediego.donorregistry.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

import com.santosediego.donorregistry.auth.services.LoginSessions;

/**
 * Spring Security, for now only as the place where the logged in session lives. EVERY ROUTE IS
 * OPEN: route protection, CSRF and the security headers come with the next part.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSessions sessions,
			SecurityContextRepository contexts) throws Exception {
		http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
				.securityContext(context -> context.securityContextRepository(contexts))
				.addFilterBefore(new SessionExpiryFilter(sessions), SecurityContextHolderFilter.class)
				// Would reject every current POST, PUT and DELETE
				.csrf(AbstractHttpConfigurer::disable)
				// The API answers JSON: no login page, no browser password prompt
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				// POST /auth/logout is ours
				.logout(AbstractHttpConfigurer::disable)
				// Would create sessions to remember requests before a login page
				.requestCache(AbstractHttpConfigurer::disable)
				// Would change every response and stop the H2 console frames (test profile)
				.headers(AbstractHttpConfigurer::disable);
		return http.build();
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	// The login is done by LoginService. This bean also keeps Spring Boot from creating its default
	// user, whose generated password would be printed in the log.
	@Bean
	AuthenticationManager authenticationManager() {
		return authentication -> {
			throw new ProviderNotFoundException("Not used: see LoginService.");
		};
	}
}
