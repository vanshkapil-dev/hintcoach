package dev.hintcoach.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record HintRequest(@NotNull @Valid ProblemRequest problem, @Min(1) @Max(3) int level) {
}
