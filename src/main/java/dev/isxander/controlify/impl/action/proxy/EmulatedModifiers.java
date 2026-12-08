/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import java.util.Set;

/// The keyboard modifier keys Controlify is currently holding on the player's behalf.
///
/// A mod loader may let a key mapping require a modifier, such as Alt+C. It then only counts the
/// mapping as pressed while the game reports that modifier as held, so pressing the mapping from
/// a controller has to hold the modifier too. Nothing is sent to the keyboard: the game's own
/// "is this modifier down" checks consult this class.
public final class EmulatedModifiers {
	private static final int[] HOLDS = new int[Modifier.values().length];

	public static void hold(Set<Modifier> modifiers) {
		for (Modifier modifier : modifiers) {
			HOLDS[modifier.ordinal()]++;
		}
	}

	public static void release(Set<Modifier> modifiers) {
		for (Modifier modifier : modifiers) {
			if (HOLDS[modifier.ordinal()] > 0) {
				HOLDS[modifier.ordinal()]--;
			}
		}
	}

	public static boolean isHeld(Modifier modifier) {
		return HOLDS[modifier.ordinal()] > 0;
	}

	/// The modifier bits a key or mouse event carries while these modifiers are held.
	public static int bits(Set<Modifier> modifiers) {
		int bits = 0;
		for (Modifier modifier : modifiers) {
			bits |= modifier.bit;
		}
		return bits;
	}

	public enum Modifier {
		SHIFT(0x1),
		CONTROL(0x2),
		ALT(0x4);

		private final int bit;

		Modifier(int bit) {
			this.bit = bit;
		}
	}

	private EmulatedModifiers() {
	}
}
