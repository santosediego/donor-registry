package com.santosediego.donorregistry.auth.dto;

/**
 * Body of the administrator creation: setup code, username and password, all typed by the user.
 * Not a record on purpose: the generated toString of a record would print all of them. It has no
 * validation annotations either: their error messages quote the rejected value.
 */
public class SetupAdminRequest {

	private String setupCode;
	private String username;
	private String password;

	public SetupAdminRequest() {
	}

	public String getSetupCode() {
		return setupCode;
	}

	public void setSetupCode(String setupCode) {
		this.setupCode = setupCode;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	// Never the values: this object may end up in a log or in an error message
	@Override
	public String toString() {
		return "SetupAdminRequest[hidden]";
	}
}
