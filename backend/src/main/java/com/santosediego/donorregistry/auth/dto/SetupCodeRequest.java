package com.santosediego.donorregistry.auth.dto;

/**
 * Body of the setup code check. Not a record on purpose: the generated toString of a record would
 * print the code.
 */
public class SetupCodeRequest {

	private String setupCode;

	public SetupCodeRequest() {
	}

	public String getSetupCode() {
		return setupCode;
	}

	public void setSetupCode(String setupCode) {
		this.setupCode = setupCode;
	}

	// Never the values: this object may end up in a log or in an error message
	@Override
	public String toString() {
		return "SetupCodeRequest[hidden]";
	}
}
