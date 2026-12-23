package com.santosediego.donorregistry.report.resources;

import java.time.Instant;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.santosediego.donorregistry.report.services.exceptions.TooManyDonorsException;
import com.santosediego.donorregistry.resources.exceptions.StandardError;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Errors of the report only, so the general handler needs no reference to this package. It handles
 * a single exception type, so it never takes over the answers of the general handler.
 */
@ControllerAdvice(basePackageClasses = ReportExceptionHandler.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReportExceptionHandler {

	@ExceptionHandler(TooManyDonorsException.class)
	public ResponseEntity<StandardError> tooManyDonors(TooManyDonorsException e, HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		StandardError err = new StandardError(Instant.now(), status.value(), "Requisição inválida", e.getMessage(),
				request.getRequestURI());
		return ResponseEntity.status(status).body(err);
	}
}
