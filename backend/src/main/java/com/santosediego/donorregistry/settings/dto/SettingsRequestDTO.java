package com.santosediego.donorregistry.settings.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of PUT /settings. The compact constructor trims the values before anything else sees them,
 * so validation and saving always work on the trimmed text.
 */
public record SettingsRequestDTO(

		@NotBlank(message = "O nome é obrigatório.")
		@Size(max = 120, message = "O nome deve ter no máximo {max} caracteres.")
		@Pattern(regexp = SettingsRequestDTO.NO_CONTROL_CHARACTERS,
				message = "O nome não pode ter quebra de linha, tabulação ou outros caracteres de controle.")
		String name,

		@Pattern(regexp = "\\d{10,11}", message = "O telefone deve conter 10 ou 11 números.")
		String phone,

		@Size(max = 120, message = "O e-mail deve ter no máximo {max} caracteres.")
		@Pattern(regexp = SettingsRequestDTO.EMAIL, message = "E-mail inválido.")
		String email) {

	// Control characters (line break and tab included) and the Unicode line and paragraph separators
	static final String NO_CONTROL_CHARACTERS = "[^\\p{Cc}\\p{Zl}\\p{Zp}]*";

	// something@something.something, without spaces or control characters, with no empty part
	// between dots. It must stay linear: it runs even on a huge value, which @Size does not stop.
	// So no quantifier inside another one: the three lookaheads each read the text once, and the
	// first part of the domain excludes the dot, which leaves only one way to match.
	static final String EMAIL = "(?!.*\\.\\.)(?!.*@\\.)(?!.*\\.$)"
			+ "[^@\\p{Z}\\p{Cc}]+@[^@.\\p{Z}\\p{Cc}]+\\.[^@\\p{Z}\\p{Cc}]+";

	public SettingsRequestDTO {
		name = trim(name);
		phone = emptyToNull(trim(phone));
		email = emptyToNull(trim(email));
	}

	/** Like strip(), but it also removes the non-breaking space that comes from copy and paste. */
	private static String trim(String value) {
		if (value == null) {
			return null;
		}
		int start = 0;
		int end = value.length();
		while (start < end && isBlankCharacter(value.charAt(start))) {
			start++;
		}
		while (end > start && isBlankCharacter(value.charAt(end - 1))) {
			end--;
		}
		return value.substring(start, end);
	}

	// Every Unicode space, plus tab and the line breaks (U+0009 to U+000D and U+0085)
	private static boolean isBlankCharacter(char c) {
		return Character.isSpaceChar(c) || (c >= '\t' && c <= '\r') || c == '\u0085';
	}

	private static String emptyToNull(String value) {
		return value == null || value.isEmpty() ? null : value;
	}

	// The default toString of a record prints every value, and these must not reach a log
	@Override
	public String toString() {
		return "SettingsRequestDTO[hidden]";
	}
}
