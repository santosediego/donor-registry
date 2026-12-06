package com.santosediego.donorregistry.auth.config;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

import com.santosediego.donorregistry.auth.services.LoginSessions;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidCsrfTokenException;
import com.santosediego.donorregistry.auth.services.exceptions.NotAuthenticatedException;

import jakarta.servlet.DispatcherType;

/**
 * Spring Security: deny by default. Only the routes listed in PUBLIC_ROUTES are open; every other
 * route, including one added later, needs a logged in session. A missing login is answered by
 * ResourceExceptionHandler (the project's error format), not by Spring Security's own response.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {

	/**
	 * The only routes that work without a login: first use, login and logout. By path, whatever the
	 * method: a wrong method still gets the 405 from the controller, as before route protection.
	 */
	private static final List<RequestMatcher> PUBLIC_ROUTES = List.of(
			PathPatternRequestMatcher.withDefaults().matcher("/setup/status"),
			PathPatternRequestMatcher.withDefaults().matcher("/setup/code/verify"),
			PathPatternRequestMatcher.withDefaults().matcher("/setup/admin"),
			PathPatternRequestMatcher.withDefaults().matcher("/auth/login"),
			PathPatternRequestMatcher.withDefaults().matcher("/auth/logout"));

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSessions sessions,
			SecurityContextRepository contexts,
			@Value("${server.servlet.session.cookie.secure}") boolean cookieSecure,
			@Qualifier("handlerExceptionResolver") ObjectProvider<HandlerExceptionResolver> errors) throws Exception {
		http.authorizeHttpRequests(requests -> requests
				// Spring Boot's own error forward (/error) must not turn a real error into a 401
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers(PUBLIC_ROUTES.toArray(RequestMatcher[]::new)).permitAll()
				.anyRequest().authenticated())
				.exceptionHandling(handling -> handling
						// Only CSRF can be denied: there are no roles. A request without login that fails CSRF is a 403
						.accessDeniedHandler((request, response, e) -> errors.getObject().resolveException(request,
								response, null, new InvalidCsrfTokenException()))
						.authenticationEntryPoint((request, response, e) -> errors.getObject().resolveException(request,
								response, null, new NotAuthenticatedException())))
				.securityContext(context -> context.securityContextRepository(contexts))
				.addFilterBefore(new SessionExpiryFilter(sessions), SecurityContextHolderFilter.class)
				// The token lives in a cookie the front script can read (XSRF-TOKEN) and comes back in the
				// X-XSRF-TOKEN header: a page of another site cannot read it. POST, PUT, PATCH and DELETE
				// need it; GET never does. The public routes are called without a session: no CSRF there.
				.csrf(csrf -> csrf.csrfTokenRepository(csrfTokens(cookieSecure))
						.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
						.ignoringRequestMatchers(PUBLIC_ROUTES.toArray(RequestMatcher[]::new)))
				.addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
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

	// Not HttpOnly on purpose: the front script must read it. The session cookie stays HttpOnly.
	private static CookieCsrfTokenRepository csrfTokens(boolean secure) {
		CookieCsrfTokenRepository tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
		tokens.setCookieCustomizer(cookie -> cookie.sameSite("Strict").secure(secure).path("/"));
		return tokens;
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
