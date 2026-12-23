package com.santosediego.donorregistry.services.exceptions;

/** A multipart request to a route that is not an upload route (see BodySizeLimitFilter). */
public class MultipartNotAcceptedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public MultipartNotAcceptedException() {
		super("Esta rota não aceita envio de arquivos (multipart).");
	}
}
