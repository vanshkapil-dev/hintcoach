package dev.hintcoach.dto;

/** {@code pattern} is filled only for level 3. */
public record HintResponse(int level, String content, String pattern, QuotaResponse quota) {
}
