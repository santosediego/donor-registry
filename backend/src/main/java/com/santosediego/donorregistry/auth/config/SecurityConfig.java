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
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter.XFrameOptionsMode;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatchers;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

import com.santosediego.donorregistry.auth.services.LoginSessions;
import com.santosediego.donorregistry.auth.services.SessionPasswordStamps;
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
	 * The only routes that work without a login: first use (the restoration of a backup included), login,
	 * logout and the password reset with the recovery code. By path, whatever the
	 * method: a wrong method still gets the 405 from the controller, as before route protection.
	 */
	private static final List<RequestMatcher> PUBLIC_ROUTES = List.of(
			PathPatternRequestMatcher.withDefaults().matcher("/setup/status"),
			PathPatternRequestMatcher.withDefaults().matcher("/setup/code/verify"),
			PathPatternRequestMatcher.withDefaults().matcher("/setup/admin"),
			PathPatternRequestMatcher.withDefaults().matcher("/setup/restore"),
			PathPatternRequestMatcher.withDefaults().matcher("/auth/login"),
			PathPatternRequestMatcher.withDefaults().matcher("/auth/logout"),
			PathPatternRequestMatcher.withDefaults().matcher("/auth/recovery"));

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSessions sessions, SessionPasswordStamps stamps,
			SecurityContextRepository contexts,
			@Value("${server.servlet.session.cookie.secure}") boolean cookieSecure,
			@Value("${spring.h2.console.enabled:false}") boolean h2Console,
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
				// A session opened with a password that has since changed ends here, before it is read
				.addFilterAfter(new PasswordStampFilter(stamps), SessionExpiryFilter.class)
				// The token lives in a cookie the front script can read (XSRF-TOKEN) and comes back in the
				// X-XSRF-TOKEN header: a page of another site cannot read it. POST, PUT, PATCH and DELETE
				// need it (only from the header, never from a "_csrf" parameter); GET never does. The public
				// routes are called without a session: no CSRF there.
				.csrf(csrf -> csrf.csrfTokenRepository(csrfTokens(cookieSecure))
						.csrfTokenRequestHandler(new HeaderOnlyCsrfTokenRequestHandler())
						.ignoringRequestMatchers(PUBLIC_ROUTES.toArray(RequestMatcher[]::new))
						// The H2 console (profile test only) has its own forms, which know nothing of our token
						.ignoringRequestMatchers(h2ConsolePath(h2Console)))
				.addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
				// The API answers JSON: no login page, no browser password prompt
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				// POST /auth/logout is ours
				.logout(AbstractHttpConfigurer::disable)
				// Would create sessions to remember requests before a login page
				.requestCache(AbstractHttpConfigurer::disable)
				// Defaults kept: nosniff and Cache-Control no-store (CPF and blood type must not be cached).
				// Added below: the framing ban, Referrer-Policy and a CSP for a JSON-only API.
				.headers(headers -> {
					RequestMatcher console = h2ConsolePath(h2Console);
					headers.frameOptions(frame -> frame.disable())
							.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
							// Only means something over HTTPS: Spring Security sends it for secure requests only
							.httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(false))
							// The H2 console is made of frames and scripts: the strict ones do not apply to it
							.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(console,
									new XFrameOptionsHeaderWriter(XFrameOptionsMode.SAMEORIGIN)))
							.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(RequestMatchers.not(console),
									new XFrameOptionsHeaderWriter(XFrameOptionsMode.DENY)))
							.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(RequestMatchers.not(console),
									new ContentSecurityPolicyHeaderWriter("default-src 'none'; frame-ancestors 'none'")));
				});
		return http.build();
	}

	// The H2 console only exists with spring.h2.console.enabled=true (profile test); otherwise nothing matches
	private static RequestMatcher h2ConsolePath(boolean enabled) {
		return enabled ? PathPatternRequestMatcher.withDefaults().matcher("/h2-console/**") : request -> false;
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
