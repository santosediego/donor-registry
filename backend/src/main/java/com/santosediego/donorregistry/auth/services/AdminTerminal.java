package com.santosediego.donorregistry.auth.services;

/**
 * What the administrator reset command needs from the terminal. A small interface so the tests can
 * answer for the person at the keyboard; the real one is ConsoleAdminTerminal.
 */
public interface AdminTerminal {

	/** True only when a person is typing at a terminal (not for redirected or piped input). */
	boolean isInteractive();

	/** Reads a password without echo. Null when the input ended. The caller clears the array. */
	char[] readPassword(String prompt);

	/** Writes a line to the terminal, never to the log. */
	void show(String line);
}
