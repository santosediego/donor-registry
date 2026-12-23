package com.santosediego.donorregistry.config;

import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.util.unit.DataSize;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
class BodySizeLimitConfig {

	// Registered by hand to choose the place in the chain: Spring Security is at -100 and the filter of
	// PUT and DELETE forms at -9900, so this one must come before both (a lower number runs first)
	@Bean
	FilterRegistrationBean<BodySizeLimitFilter> bodySizeLimitFilter(
			@Value("${app.max-body-size}") DataSize limit,
			@Value("${app.backup.max-file-size}") DataSize backupFile,
			@Qualifier("handlerExceptionResolver") ObjectProvider<HandlerExceptionResolver> errors) {
		FilterRegistrationBean<BodySizeLimitFilter> registration = new FilterRegistrationBean<>(
				new BodySizeLimitFilter(limit.toBytes(), restoreLimit(backupFile), errors));
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
		return registration;
	}

	// The restoration of a backup (public) takes a file larger than the global limit, and only it: the
	// body is the password frame (2 bytes of length, at most 1 KiB of password) and the file. Only the
	// route text is known here, nothing of the backup package.
	private static Map<String, BodySizeLimitFilter.RouteLimit> restoreLimit(DataSize file) {
		return Map.of("POST /setup/restore",
				new BodySizeLimitFilter.RouteLimit(file.toBytes() + 2_048, file.toMegabytes() + " MB"));
	}
}
