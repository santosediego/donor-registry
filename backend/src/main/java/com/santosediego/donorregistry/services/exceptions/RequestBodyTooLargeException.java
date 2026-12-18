package com.santosediego.donorregistry.services.exceptions;

/** A request body above the limit of its route (see BodySizeLimitFilter). The message never carries the body. */
public class RequestBodyTooLargeException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	/** The limit of the global rule, as shown to the user. */
	public static final String DEFAULT_LIMIT = "64 KB";

	private final String limit;

	public RequestBodyTooLargeException() {
		this(DEFAULT_LIMIT);
	}

	/** limit: the limit of this route as shown to the user (for example "32 MB"). */
	public RequestBodyTooLargeException(String limit) {
		super("O corpo da requisição é grande demais.");
		this.limit = limit;
	}

	public String getLimit() {
		return limit;
	}
}
