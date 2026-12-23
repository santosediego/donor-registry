package com.santosediego.donorregistry.support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.santosediego.donorregistry.auth.services.AdminTerminal;

/** A terminal that answers for the person: the passwords come ready, and everything shown is recorded. */
public class FakeAdminTerminal implements AdminTerminal {

	private final boolean interactive;
	private final Deque<String> typed = new ArrayDeque<>();
	private final List<String> prompts = new ArrayList<>();
	private final List<String> shown = new ArrayList<>();

	public FakeAdminTerminal(boolean interactive, String... typedPasswords) {
		this.interactive = interactive;
		this.typed.addAll(List.of(typedPasswords));
	}

	@Override
	public boolean isInteractive() {
		return interactive;
	}

	@Override
	public char[] readPassword(String prompt) {
		prompts.add(prompt);
		String next = typed.poll();
		return next == null ? null : next.toCharArray();
	}

	@Override
	public void show(String line) {
		shown.add(line);
	}

	public List<String> prompts() {
		return prompts;
	}

	public String shownText() {
		return String.join("\n", shown);
	}
}
