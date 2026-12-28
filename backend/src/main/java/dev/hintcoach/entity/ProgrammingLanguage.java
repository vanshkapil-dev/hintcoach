package dev.hintcoach.entity;

/** Languages that "Check my code" supports. Any other value in a request is rejected with a 400. */
public enum ProgrammingLanguage {

	JAVA("Java"),
	CPP("C++"),
	PYTHON("Python"),
	JAVASCRIPT("JavaScript");

	private final String label;

	ProgrammingLanguage(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
