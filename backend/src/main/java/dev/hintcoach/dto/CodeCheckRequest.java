package dev.hintcoach.dto;

import dev.hintcoach.entity.ProgrammingLanguage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CodeCheckRequest(
		@NotNull @Valid ProblemRequest problem,
		@NotNull ProgrammingLanguage language,
		@NotBlank @Size(max = 10_000) String code) {

	/** Records print every field by default. This keeps the user's code out of logs. */
	@Override
	public String toString() {
		return "CodeCheckRequest[language=" + language + "]";
	}
}
