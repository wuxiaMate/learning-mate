package com.wuxiamate.focus.enums;

public enum SessionPlace {
	CAVE(SessionKind.SECLUSION),
	CHAMBER(SessionKind.SECLUSION),
	WATERFALL(SessionKind.SECLUSION),
	PLUM(SessionKind.BREATHING),
	YARD(SessionKind.BREATHING),
	PAVILION(SessionKind.BREATHING);

	private final SessionKind kind;

	SessionPlace(SessionKind kind) {
		this.kind = kind;
	}

	public boolean supports(SessionKind kind) {
		return this.kind == kind;
	}
}
