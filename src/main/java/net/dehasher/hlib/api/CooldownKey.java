package net.dehasher.hlib.api;

public interface CooldownKey {
	String name();
	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	boolean isStrict();
}