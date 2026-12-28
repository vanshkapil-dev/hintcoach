package dev.hintcoach.integration;

/** A checked answer and the model that wrote it. It can be the main model or the fallback model. */
public record AiAnswer<T>(T value, String model) {
}
