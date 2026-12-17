package com.santosediego.donorregistry.services.exceptions;

/** A request body above the global limit (see BodySizeLimitFilter). The message never carries the body. */
public class RequestBodyTooLargeException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public RequestBodyTooLargeException() {
		super("O corpo da requisição é grande demais.");
	}
}
