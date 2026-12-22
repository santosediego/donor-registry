package com.santosediego.donorregistry.resources.exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class ResourceExceptionHandlerTest {

	@Test
	@DisplayName("Dado erros de validação fora de ordem, quando monta a resposta, então errors vem por campo e depois por mensagem")
	void sortsFieldErrorsByFieldAndMessage() {
		// Arrange: the validator gives no order, so the test hands them in the worst one
		BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "donor");
		binding.addError(new FieldError("donor", "phone", "b"));
		binding.addError(new FieldError("donor", "name", "b"));
		binding.addError(new FieldError("donor", "name", "a"));
		binding.addError(new FieldError("donor", "cpf", "z"));
		MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);
		when(exception.getBindingResult()).thenReturn(binding);

		// Act
		ValidationError body = new ResourceExceptionHandler()
				.validation(exception, new MockHttpServletRequest("POST", "/donors")).getBody();

		// Assert
		assertThat(body.getErrors()).extracting(FieldMessage::getFieldName, FieldMessage::getMessage)
				.containsExactly(tuple("cpf", "z"), tuple("name", "a"), tuple("name", "b"), tuple("phone", "b"));
	}
}
