package com.santosediego.donorregistry.auth.dto;

/**
 * The answer to a created administrator: the id and the recovery code, shown this one time. Never
 * the username, the password or a hash. Not a record on purpose: the generated toString would print
 * the code.
 */
public class AdminCreatedDTO {

	private final Long id;
	private final String recoveryCode;

	public AdminCreatedDTO(Long id, String recoveryCode) {
		this.id = id;
		this.recoveryCode = recoveryCode;
	}

	public Long getId() {
		return id;
	}

	public String getRecoveryCode() {
		return recoveryCode;
	}

	// Never the code: this object may end up in a log or in an error message
	@Override
	public String toString() {
		return "AdminCreatedDTO[id=" + id + "]";
	}
}
