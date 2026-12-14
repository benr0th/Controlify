/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.ingame;

import dev.isxander.controlify.impl.action.KeyMappingHandle;
import dev.isxander.controlify.impl.platform.client.PlatformClientUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.phys.Vec2;
import org.apache.commons.lang3.Validate;
import net.minecraft.client.player.ClientInput;
import net.minecraft.world.entity.player.Input;

public class DualInput extends ClientInput {
	private final ClientInput input1, input2;
	private boolean controllerJump, controllerShift;

	public DualInput(ClientInput input1, ClientInput input2) {
		Validate.isTrue(!(input1 instanceof DualInput), "Cannot nest DualInputs");
		Validate.isTrue(!(input2 instanceof DualInput), "Cannot nest DualInputs");

		this.input1 = input1;
		this.input2 = input2;
	}

	@Override
	public void tick() {
		// The keyboard input reads the movement key mappings, which must not echo the controller.
		MovementKeyMirror.withoutMirror(input1::tick);
		input2.tick();

		Vec2 input1MoveVec = InGameInputHandler.getMoveVec(input1);
		Vec2 input2MoveVec = InGameInputHandler.getMoveVec(input2);
		this.setMoveVec(
				Math.clamp(input1MoveVec.y + input2MoveVec.y, -1, 1),
				Math.clamp(input1MoveVec.x + input2MoveVec.x, -1, 1)
		);

		Input input1 = this.input1.keyPresses;
		Input input2 = this.input2.keyPresses;
		this.keyPresses = new Input(
				input1.forward() || input2.forward(),
				input1.backward() || input2.backward(),
				input1.left() || input2.left(),
				input1.right() || input2.right(),
				input1.jump() || input2.jump(),
				input1.shift() || input2.shift(),
				input1.sprint() || input2.sprint()
		);

		// Some mods, such as elevators, only read the player's input when the loader reports a
		// key event, which the controller never causes. Posted after the input is updated so
		// that they see the new state.
		Options options = Minecraft.getInstance().options;
		if (input2.jump() != this.controllerJump) {
			this.controllerJump = input2.jump();
			postKeyEvent(options.keyJump, this.controllerJump);
		}
		if (input2.shift() != this.controllerShift) {
			this.controllerShift = input2.shift();
			postKeyEvent(options.keyShift, this.controllerShift);
		}
	}

	private static void postKeyEvent(KeyMapping keyMapping, boolean pressed) {
		PlatformClientUtil.postInputEvent(((KeyMappingHandle) keyMapping).controlify$boundKey(), 0, pressed);
	}

	private void setMoveVec(float forward, float left) {
		this.moveVector = new Vec2(left, forward);
	}
}
