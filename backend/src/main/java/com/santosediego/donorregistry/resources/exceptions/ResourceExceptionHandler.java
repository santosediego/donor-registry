package com.santosediego.donorregistry.resources.exceptions;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidAccountDataException;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidCredentialsException;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidCsrfTokenException;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidNewPasswordException;
import com.santosediego.donorregistry.auth.services.exceptions.LoginBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.NotAuthenticatedException;
import com.santosediego.donorregistry.auth.services.exceptions.PasswordHashBusyException;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidRecoveryCodeException;
import com.santosediego.donorregistry.auth.services.exceptions.PasswordChangeBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.RecoveryBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupClosedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeRejectedException;
import com.santosediego.donorregistry.auth.services.exceptions.WrongCurrentPasswordException;
import com.santosediego.donorregistry.donor.resources.exceptions.ImportError;
import com.santosediego.donorregistry.donor.services.exceptions.DuplicateCpfException;
import com.santosediego.donorregistry.donor.services.exceptions.ExportInterruptedException;
import com.santosediego.donorregistry.donor.services.exceptions.ImportConflictException;
import com.santosediego.donorregistry.donor.services.exceptions.ImportFileTooLargeException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidEnumValueException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportFileException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidImportLinesException;
import com.santosediego.donorregistry.donor.services.exceptions.InvalidSortException;
import com.santosediego.donorregistry.services.exceptions.MultipartNotAcceptedException;
import com.santosediego.donorregistry.services.exceptions.NullCharacterException;
import com.santosediego.donorregistry.services.exceptions.RequestBodyTooLargeException;
import com.santosediego.donorregistry.donor.services.exceptions.ResourceNotFoundException;
import com.santosediego.donorregistry.settings.services.exceptions.InvalidLogoException;
import com.santosediego.donorregistry.settings.services.exceptions.LogoNotFoundException;
import com.santosediego.donorregistry.settings.services.exceptions.LogoTooLargeException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ControllerAdvice
public class ResourceExceptionHandler {

	private static final Logger LOG = LoggerFactory.getLogger(ResourceExceptionHandler.class);

	private static final String IMPORT_PATH = "/donors/import";

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<StandardError> notFound(ResourceNotFoundException e, HttpServletRequest request) {
		return build(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage(), request);
	}

	@ExceptionHandler(DuplicateCpfException.class)
	public ResponseEntity<StandardError> duplicateCpf(DuplicateCpfException e, HttpServletRequest request) {
		return build(HttpStatus.CONFLICT, "Conflito", e.getMessage(), request);
	}

	@ExceptionHandler(InvalidEnumValueException.class)
	public ResponseEntity<StandardError> invalidEnum(InvalidEnumValueException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), request);
	}

	// U+0000 in text from outside (JSON body or query string). Fixed message: never the text itself
	@ExceptionHandler(NullCharacterException.class)
	public ResponseEntity<StandardError> nullCharacter(NullCharacterException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), request);
	}

	// Global body limit (BodySizeLimitFilter). Nothing of the body in the answer or in the log
	@ExceptionHandler(RequestBodyTooLargeException.class)
	public ResponseEntity<StandardError> bodyTooLarge(RequestBodyTooLargeException e, HttpServletRequest request) {
		return build(HttpStatus.CONTENT_TOO_LARGE, "Corpo grande demais",
				"O corpo da requisição é grande demais. O limite é " + e.getLimit() + ".", request);
	}

	@ExceptionHandler(MultipartNotAcceptedException.class)
	public ResponseEntity<StandardError> multipartNotAccepted(MultipartNotAcceptedException e,
			HttpServletRequest request) {
		return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de conteúdo não aceito", e.getMessage(), request);
	}

	@ExceptionHandler(InvalidSortException.class)
	public ResponseEntity<StandardError> invalidSort(InvalidSortException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), request);
	}

	// CSV export. Once part of the file is gone, the status cannot change: the exception goes on to the
	// server, which drops the connection, so a cut file is not taken for a complete one
	@ExceptionHandler(ExportInterruptedException.class)
	public ResponseEntity<StandardError> exportInterrupted(ExportInterruptedException e, HttpServletRequest request,
			HttpServletResponse response) {
		if (response.isCommitted()) {
			throw e;
		}
		response.reset();
		return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Erro inesperado. Tente novamente mais tarde.",
				request);
	}

	// First use (package auth). Closed means there is an administrator or no code is loaded: one answer for both
	@ExceptionHandler(SetupClosedException.class)
	public ResponseEntity<StandardError> setupClosed(SetupClosedException e, HttpServletRequest request) {
		return build(HttpStatus.NOT_FOUND, "Recurso não encontrado", "Recurso não encontrado.", request);
	}

	@ExceptionHandler(SetupCodeRejectedException.class)
	public ResponseEntity<SetupCodeError> setupCodeRejected(SetupCodeRejectedException e,
			HttpServletRequest request) {
		HttpStatus status = HttpStatus.FORBIDDEN;
		int left = e.getAttemptsLeft();
		SetupCodeError err = new SetupCodeError(Instant.now(), status.value(), "Código incorreto",
				"Código de configuração incorreto. " + (left == 1 ? "Resta 1 tentativa." : "Restam " + left + " tentativas."),
				request.getRequestURI(), left);
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(SetupCodeBlockedException.class)
	public ResponseEntity<StandardError> setupCodeBlocked(SetupCodeBlockedException e, HttpServletRequest request) {
		return tooManyAttempts(e.getRetryAfter(), request);
	}

	// Login (package auth). One answer for a wrong username and for a wrong password
	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<StandardError> invalidCredentials(InvalidCredentialsException e,
			HttpServletRequest request) {
		return build(HttpStatus.UNAUTHORIZED, "Não autorizado", "Usuário ou senha incorretos.", request);
	}

	// Protected route without a valid login. Same answer whatever the reason (no cookie, expired, ended)
	@ExceptionHandler(NotAuthenticatedException.class)
	public ResponseEntity<StandardError> notAuthenticated(NotAuthenticatedException e, HttpServletRequest request) {
		return build(HttpStatus.UNAUTHORIZED, "Não autorizado", "Autenticação necessária.", request);
	}

	// A request that changes data without a valid CSRF token
	@ExceptionHandler(InvalidCsrfTokenException.class)
	public ResponseEntity<StandardError> invalidCsrfToken(InvalidCsrfTokenException e, HttpServletRequest request) {
		return build(HttpStatus.FORBIDDEN, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", request);
	}

	@ExceptionHandler(LoginBlockedException.class)
	public ResponseEntity<StandardError> loginBlocked(LoginBlockedException e, HttpServletRequest request) {
		return tooManyAttempts(e.getRetryAfter(), request);
	}

	private ResponseEntity<StandardError> tooManyAttempts(Duration retryAfter, HttpServletRequest request) {
		HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
		long seconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);
		long minutes = (seconds + 59) / 60;
		StandardError err = new StandardError(Instant.now(), status.value(), "Muitas tentativas",
				"Muitas tentativas incorretas. Tente de novo em " + minutes + (minutes == 1 ? " minuto." : " minutos."),
				request.getRequestURI());
		return ResponseEntity.status(status).header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds)).body(err);
	}

	// No slot to hash or verify a password (login, password change, recovery code, first use)
	@ExceptionHandler(PasswordHashBusyException.class)
	public ResponseEntity<StandardError> passwordHashBusy(PasswordHashBusyException e, HttpServletRequest request) {
		HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
		long seconds = Math.max(1, (e.getRetryAfter().toMillis() + 999) / 1000);
		StandardError err = new StandardError(Instant.now(), status.value(), "Servidor ocupado",
				"O servidor está ocupado verificando senhas. Tente de novo em alguns segundos.",
				request.getRequestURI());
		return ResponseEntity.status(status).header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds)).body(err);
	}

	@ExceptionHandler(InvalidAccountDataException.class)
	public ResponseEntity<ValidationError> invalidAccountData(InvalidAccountDataException e,
			HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError err = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Há campos com valores inválidos.", request.getRequestURI());
		e.getUsernameErrors().forEach(message -> err.addError("username", message));
		e.getPasswordErrors().forEach(message -> err.addError("password", message));
		return ResponseEntity.status(status).body(err);
	}

	// Password change (package auth). Not a 401: on a protected route the front reads 401 as "session expired"
	@ExceptionHandler(WrongCurrentPasswordException.class)
	public ResponseEntity<ValidationError> wrongCurrentPassword(WrongCurrentPasswordException e,
			HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError err = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Há campos com valores inválidos.", request.getRequestURI());
		err.addError("currentPassword", "Senha atual incorreta.");
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(InvalidNewPasswordException.class)
	public ResponseEntity<ValidationError> invalidNewPassword(InvalidNewPasswordException e,
			HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError err = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Há campos com valores inválidos.", request.getRequestURI());
		e.getErrors().forEach(message -> err.addError("newPassword", message));
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(PasswordChangeBlockedException.class)
	public ResponseEntity<StandardError> passwordChangeBlocked(PasswordChangeBlockedException e,
			HttpServletRequest request) {
		return tooManyAttempts(e.getRetryAfter(), request);
	}

	// Recovery code (package auth). One answer for wrong, malformed, missing, no administrator and
	// already used. A 403, not a 401: the front reads 401 as "log in"
	@ExceptionHandler(InvalidRecoveryCodeException.class)
	public ResponseEntity<StandardError> invalidRecoveryCode(InvalidRecoveryCodeException e,
			HttpServletRequest request) {
		return build(HttpStatus.FORBIDDEN, "Código incorreto", "Código de recuperação inválido.", request);
	}

	@ExceptionHandler(RecoveryBlockedException.class)
	public ResponseEntity<StandardError> recoveryBlocked(RecoveryBlockedException e, HttpServletRequest request) {
		return tooManyAttempts(e.getRetryAfter(), request);
	}

	// Logo (package settings). The message never carries the file name or its content
	@ExceptionHandler(InvalidLogoException.class)
	public ResponseEntity<ValidationError> invalidLogo(InvalidLogoException e, HttpServletRequest request) {
		return invalidFile("file", e.getMessage(), request);
	}

	@ExceptionHandler(LogoNotFoundException.class)
	public ResponseEntity<StandardError> logoNotFound(LogoNotFoundException e, HttpServletRequest request) {
		return build(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage(), request);
	}

	// Two sources, one answer: the multipart limit of the server and the rule of the logo itself.
	// The server limit is shared with the CSV import, so there the route tells which limit to name
	@ExceptionHandler({ MaxUploadSizeExceededException.class, LogoTooLargeException.class })
	public ResponseEntity<StandardError> fileTooLarge(Exception e, HttpServletRequest request) {
		if (request.getRequestURI().endsWith(IMPORT_PATH)) {
			return importTooLarge(request);
		}
		return tooLarge("1 MB", request);
	}

	// CSV import. Only counts go to the log: never a value, a name or the file name
	@ExceptionHandler(ImportFileTooLargeException.class)
	public ResponseEntity<StandardError> importFileTooLarge(ImportFileTooLargeException e,
			HttpServletRequest request) {
		return importTooLarge(request);
	}

	@ExceptionHandler(InvalidImportFileException.class)
	public ResponseEntity<ValidationError> invalidImportFile(InvalidImportFileException e,
			HttpServletRequest request) {
		logImportRejected(1);
		return invalidFile("file", e.getMessage(), request);
	}

	@ExceptionHandler(InvalidImportLinesException.class)
	public ResponseEntity<ImportError> invalidImportLines(InvalidImportLinesException e, HttpServletRequest request) {
		logImportRejected(e.getTotal());
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ImportError err = new ImportError(Instant.now(), status.value(), "Dados inválidos",
				"O arquivo tem linhas inválidas. Nada foi importado.", request.getRequestURI(), e.getTotal(),
				e.getErrors());
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(ImportConflictException.class)
	public ResponseEntity<StandardError> importConflict(ImportConflictException e, HttpServletRequest request) {
		logImportRejected(1);
		return build(HttpStatus.CONFLICT, "Conflito",
				"Um CPF do arquivo foi cadastrado durante a importação. Nada foi gravado. Tente de novo.", request);
	}

	private ResponseEntity<StandardError> importTooLarge(HttpServletRequest request) {
		logImportRejected(1);
		return tooLarge("5 MB", request);
	}

	private ResponseEntity<StandardError> tooLarge(String limit, HttpServletRequest request) {
		return build(HttpStatus.CONTENT_TOO_LARGE, "Arquivo grande demais",
				"O arquivo enviado é grande demais. O limite é " + limit + ".", request);
	}

	private static void logImportRejected(int errors) {
		LOG.warn("Donor import rejected (errors={})", errors);
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	public ResponseEntity<ValidationError> missingFile(MissingServletRequestPartException e,
			HttpServletRequest request) {
		return invalidFile(e.getRequestPartName(), "Envie o arquivo no campo \"file\".", request);
	}

	// A multipart body the server cannot read. Without this it would be a 500
	@ExceptionHandler(MultipartException.class)
	public ResponseEntity<StandardError> malformedUpload(MultipartException e, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", "Envio de arquivo inválido.", request);
	}

	private ResponseEntity<ValidationError> invalidFile(String field, String message, HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError err = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Há campos com valores inválidos.", request.getRequestURI());
		err.addError(field, message);
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ValidationError> validation(MethodArgumentNotValidException e,
			HttpServletRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		ValidationError err = new ValidationError(Instant.now(), status.value(), "Dados inválidos",
				"Há campos com valores inválidos.", request.getRequestURI());
		// The validator gives no order: sorted, the same request always gets the same list
		e.getBindingResult().getFieldErrors().stream()
				.sorted(Comparator.comparing(FieldError::getField)
						.thenComparing(f -> String.valueOf(f.getDefaultMessage())))
				.forEach(f -> err.addError(f.getField(), f.getDefaultMessage()));
		return ResponseEntity.status(status).body(err);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<StandardError> unreadable(HttpMessageNotReadableException e,
			HttpServletRequest request) {
		// Jackson wraps what a deserializer throws: the null character comes out of the chain
		for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
			if (cause instanceof NullCharacterException nul) {
				return nullCharacter(nul, request);
			}
			// The counting stream throws from inside the reader of the JSON
			if (cause instanceof RequestBodyTooLargeException large) {
				return bodyTooLarge(large, request);
			}
		}
		// The cause is not echoed: it may contain part of the submitted data
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida",
				"Corpo da requisição inválido. Verifique o JSON e as datas enviadas.", request);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<StandardError> typeMismatch(MethodArgumentTypeMismatchException e,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", "Valor inválido para o parâmetro '"
				+ e.getName() + "'.", request);
	}

	// Raised by Tomcat when it reads a malformed query parameter (e.g. "%zz" or a lone "%").
	// Not echoed: the message would expose the raw value and internal details.
	@ExceptionHandler(InvalidParameterException.class)
	public ResponseEntity<StandardError> malformedParameter(InvalidParameterException e,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", "A URL contém um parâmetro mal codificado.",
				request);
	}

	// Last resort: nothing internal (message, stack trace) goes in the response body
	@ExceptionHandler(Exception.class)
	public ResponseEntity<StandardError> unexpected(Exception e, HttpServletRequest request) {
		if (e instanceof ErrorResponse errorResponse) {
			// Framework errors with their own status (405, 415, ...) keep that status
			HttpStatus status = HttpStatus.valueOf(errorResponse.getStatusCode().value());
			return build(status, status.getReasonPhrase(), "Não foi possível processar a requisição.", request);
		}
		LOG.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), e);
		return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Erro inesperado. Tente novamente mais tarde.",
				request);
	}

	private ResponseEntity<StandardError> build(HttpStatus status, String error, String message,
			HttpServletRequest request) {
		StandardError err = new StandardError(Instant.now(), status.value(), error, message,
				request.getRequestURI());
		return ResponseEntity.status(status).body(err);
	}
}
