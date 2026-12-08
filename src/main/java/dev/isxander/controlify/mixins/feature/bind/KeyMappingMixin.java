/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.bind;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.ingame.MovementKeyMirror;
import org.spongepowered.asm.mixin.injection.At;
import dev.isxander.controlify.impl.action.KeyMappingHandle;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(KeyMapping.class)
public class KeyMappingMixin implements KeyMappingHandle {
	@Shadow
	private int clickCount;

	@Shadow
	private boolean isDown;

	@Shadow
	protected InputConstants.Key key;

	@ModifyReturnValue(method = "isDown", at = @At("RETURN"))
	private boolean mirrorControllerMovement(boolean down) {
		return down || MovementKeyMirror.isHeld((KeyMapping) (Object) this);
	}

	@Override
	public InputConstants.Key controlify$boundKey() {
		return this.key;
	}

	@Override
	public void controlify$click() {
		this.clickCount++;
	}

	@Override
	public void controlify$setDown(boolean down) {
		this.isDown = down;
	}
}
