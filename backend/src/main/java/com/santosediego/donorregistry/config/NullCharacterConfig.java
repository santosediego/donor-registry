package com.santosediego.donorregistry.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import tools.jackson.databind.module.SimpleModule;

/** The two doors of text from outside: JSON bodies (Jackson module) and the query string (interceptor). */
@Configuration(proxyBeanMethods = false)
class NullCharacterConfig implements WebMvcConfigurer {

	// Spring Boot registers every Module bean in its JsonMapper
	@Bean
	SimpleModule nullRejectingStringModule() {
		return new SimpleModule("null-rejecting-strings").addDeserializer(String.class,
				new NullRejectingStringDeserializer());
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new NullCharacterInterceptor());
	}
}
