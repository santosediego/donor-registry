package com.santosediego.donorregistry.auth.dto;

/**
 * Body of the password change. Not a record on purpose: the generated toString of a record would
 * print both passwords. No validation annotations either: their error messages quote the rejected value.
 */
public class ChangePasswordRequest {

	private String currentPassword;
	private String newPassword;

	public ChangePasswordRequest() {
	}

	public String getCurrentPassword() {
		return currentPassword;
	}

	public void setCurrentPassword(String currentPassword) {
		this.currentPassword = currentPassword;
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
		return "ChangePasswordRequest[hidden]";
	}
}
