package dev.hintcoach.entity;

/** The fixed list of patterns. Gemini must pick one of these, so our statistics stay clean. */
public enum DsaPattern {

	ARRAYS("Arrays"),
	STRINGS("Strings"),
	HASHING("Hashing"),
	TWO_POINTERS("Two Pointers"),
	SLIDING_WINDOW("Sliding Window"),
	BINARY_SEARCH("Binary Search"),
	STACK("Stack"),
	QUEUE("Queue"),
	LINKED_LIST("Linked List"),
	TREES("Trees"),
	GRAPHS("Graphs"),
	DYNAMIC_PROGRAMMING("Dynamic Programming"),
	GREEDY("Greedy"),
	BACKTRACKING("Backtracking"),
	HEAP("Heap"),
	BIT_MANIPULATION("Bit Manipulation"),
	MATH("Math"),
	/** Problems outside DSA, for example SQL or shell problems. */
	OTHER("Other");

	private final String label;

	DsaPattern(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
