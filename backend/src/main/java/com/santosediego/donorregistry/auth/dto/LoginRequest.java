package com.santosediego.donorregistry.auth.dto;

/**
 * Body of the login. Not a record on purpose: the generated toString of a record would print both
 * values. No validation annotations either: their error messages quote the rejected value.
 */
public class LoginRequest {

	private String username;
	private String password;

	public LoginRequest() {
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
		return "LoginRequest[hidden]";
	}
}
