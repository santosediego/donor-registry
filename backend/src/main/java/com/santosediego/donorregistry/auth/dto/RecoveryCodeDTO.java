package com.santosediego.donorregistry.auth.dto;

/** The new recovery code, shown this one time. Not a record on purpose: its toString would print the code. */
public class RecoveryCodeDTO {

	private final String recoveryCode;

	public RecoveryCodeDTO(String recoveryCode) {
		this.recoveryCode = recoveryCode;
	}

	public String getRecoveryCode() {
		return recoveryCode;
	}

	// Never the code: this object may end up in a log or in an error message
	@Override
	public String toString() {
		return "RecoveryCodeDTO[hidden]";
	}
}
