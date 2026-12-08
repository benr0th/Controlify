/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.ingame;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.player.Input;

/// Makes the vanilla movement and jump key mappings read as held while the controller moves
/// the player.
///
/// The controller drives the player's input directly and never touches those key mappings.
/// Mods that ask the mappings themselves, such as a jetpack checking whether jump is held,
/// would otherwise see nothing. The mappings are not really set down, because the keyboard
/// input that runs beside the controller's would then add a full-strength key press on top of
/// the analogue stick; it is exempted while it reads them.
///
/// Sneak and sprint are left out: their mappings can be toggles and track their own state.
public final class MovementKeyMirror {
	private static Input state = Input.EMPTY;
	private static boolean suppressed;

	/// Records what the controller is doing this tick.
	static void update(Input input) {
		state = input;
	}

	/// Runs the keyboard's own reading of the mappings without the controller's state mixed in.
	static void withoutMirror(Runnable keyboardRead) {
		suppressed = true;
		try {
			keyboardRead.run();
		} finally {
			suppressed = false;
		}
	}

	public static boolean isHeld(KeyMapping keyMapping) {
		if (suppressed || state == Input.EMPTY) {
			return false;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Options options = minecraft.options;
		boolean held = keyMapping == options.keyJump ? state.jump()
				: keyMapping == options.keyUp ? state.forward()
				: keyMapping == options.keyDown ? state.backward()
				: keyMapping == options.keyLeft ? state.left()
				: keyMapping == options.keyRight && state.right();
		// The state goes stale once the controller stops driving the player.
		return held && minecraft.player != null && minecraft.player.input instanceof DualInput;
	}

	private MovementKeyMirror() {
	}
}
