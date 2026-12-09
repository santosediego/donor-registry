package com.santosediego.donorregistry.auth.dto;

/**
 * Body of the password reset with the recovery code. Not a record on purpose: the generated toString
 * of a record would print the code and the password. No validation annotations either: their error
 * messages quote the rejected value.
 */
public class RecoveryRequest {

	private String recoveryCode;
	private String newPassword;

	public RecoveryRequest() {
	}

	public String getRecoveryCode() {
		return recoveryCode;
	}

	public void setRecoveryCode(String recoveryCode) {
		this.recoveryCode = recoveryCode;
	}

	public String getNewPassword() {
		return newPassword;
	}

	public void setNewPassword(String newPassword) {
		this.newPassword = newPassword;
	}

	// Never the values: this object may end up in a log or in an error message
	@Override
	public String toString() {
		return "RecoveryRequest[hidden]";
	}
}
