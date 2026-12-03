package com.qv.qvsmod.chat;

/** Where a chat command came from, and the Hypixel command used to answer there. */
public enum Channel {
	PARTY("pc", "party"),
	GUILD("gc", "guild"),
	OFFICER("oc", "guild officer");

	public final String replyCommand;
	public final String label;

	Channel(String replyCommand, String label) {
		this.replyCommand = replyCommand;
		this.label = label;
	}
}
