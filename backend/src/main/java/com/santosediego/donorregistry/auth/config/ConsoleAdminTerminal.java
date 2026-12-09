package com.santosediego.donorregistry.auth.config;

import java.io.Console;

import com.santosediego.donorregistry.auth.services.AdminTerminal;

/** The real terminal: System.console(), which reads a password without echo. */
public class ConsoleAdminTerminal implements AdminTerminal {

	private final Console console = System.console();

	@Override
	public boolean isInteractive() {
		return console != null && console.isTerminal();
	}

	@Override
	public char[] readPassword(String prompt) {
		return console.readPassword("%s", prompt);
	}

	@Override
	public void show(String line) {
		if (console == null) {
			System.out.println(line); // no terminal: only the refusal messages get here
			return;
		}
		console.writer().println(line);
		console.flush();
	}
}
