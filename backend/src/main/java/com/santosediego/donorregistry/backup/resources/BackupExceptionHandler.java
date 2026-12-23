package com.santosediego.donorregistry.backup.resources;

import java.time.Instant;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.santosediego.donorregistry.backup.services.exceptions.BackupBusyException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupInvalidContentException;
import com.santosediego.donorregistry.backup.services.exceptions.InstallationHasDonorsException;
import com.santosediego.donorregistry.backup.services.exceptions.InvalidRestoreRequestException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupDecryptionException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupPasswordException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupTooLargeException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupVersionTooNewException;
import com.santosediego.donorregistry.backup.services.exceptions.NotABackupException;
import com.santosediego.donorregistry.resources.exceptions.StandardError;
import com.santosediego.donorregistry.resources.exceptions.ValidationError;

import jakarta.servlet.http.HttpServletRequest;

/** The errors of the backup, in the project's error format. Nothing taken from the file or the password is repeated. */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BackupExceptionHandler {

	@ExceptionHandler(BackupPasswordException.class)
	public ResponseEntity<ValidationError> password(BackupPasswordException e, HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError error = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Dados inválidos.", request.getRequestURI());
		e.getErrors().forEach(field -> error.addError(field.field(), field.message()));
		return ResponseEntity.status(status).body(error);
	}

	@ExceptionHandler(NotABackupException.class)
	public ResponseEntity<StandardError> notABackup(NotABackupException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida",
				"O arquivo não é um backup válido do Registro de Doadores.", request);
	}

	@ExceptionHandler(BackupDecryptionException.class)
	public ResponseEntity<StandardError> decryption(BackupDecryptionException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", "Senha do backup incorreta ou arquivo alterado.",
				request);
	}

	@ExceptionHandler(BackupVersionTooNewException.class)
	public ResponseEntity<StandardError> tooNew(BackupVersionTooNewException e, HttpServletRequest request) {
		return build(HttpStatus.UNPROCESSABLE_ENTITY, "Backup de versão mais recente",
				"Este backup foi gerado por uma versão mais recente do sistema. Atualize a aplicação antes de restaurar.",
				request);
	}

	@ExceptionHandler(BackupInvalidContentException.class)
	public ResponseEntity<ValidationError> invalidContent(BackupInvalidContentException e, HttpServletRequest request) {
		HttpStatus status = HttpStatus.UNPROCESSABLE_ENTITY;
		ValidationError error = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"O backup contém dados inválidos.", request.getRequestURI());
		e.getProblems().forEach(problem -> error.addError("backup", problem));
		return ResponseEntity.status(status).body(error);
	}

	@ExceptionHandler(InstallationHasDonorsException.class)
	public ResponseEntity<StandardError> hasDonors(InstallationHasDonorsException e, HttpServletRequest request) {
		return build(HttpStatus.CONFLICT, "Conflito",
				"Esta instalação já tem doadores cadastrados. A restauração só funciona numa instalação nova.", request);
	}

	@ExceptionHandler(InvalidRestoreRequestException.class)
	public ResponseEntity<StandardError> invalidRequest(InvalidRestoreRequestException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", "A requisição de restauração é inválida.", request);
	}

	@ExceptionHandler(BackupTooLargeException.class)
	public ResponseEntity<StandardError> tooLarge(BackupTooLargeException e, HttpServletRequest request) {
		return build(HttpStatus.UNPROCESSABLE_ENTITY, "Backup grande demais",
				"Os dados passaram do limite que a restauração aceita. Fale com quem cuida do servidor.", request);
	}

	@ExceptionHandler(BackupBusyException.class)
	public ResponseEntity<StandardError> busy(BackupBusyException e, HttpServletRequest request) {
		HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
		StandardError error = new StandardError(Instant.now(), status.value(), "Muitas requisições",
				"O servidor está ocupado com outro backup. Tente novamente em instantes.", request.getRequestURI());
		return ResponseEntity.status(status)
				.header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, e.getRetryAfter().toSeconds())))
				.body(error);
	}

	private static ResponseEntity<StandardError> build(HttpStatus status, String title, String message,
			HttpServletRequest request) {
		return ResponseEntity.status(status)
				.body(new StandardError(Instant.now(), status.value(), title, message, request.getRequestURI()));
	}
}
