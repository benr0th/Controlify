/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.bind;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.isxander.controlify.impl.action.proxy.EmulatedModifiers;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Reports the modifier keys held for a key mapping pressed from a controller as down.
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@ModifyReturnValue(method = "hasShiftDown", at = @At("RETURN"))
	private boolean emulateShift(boolean down) {
		return down || EmulatedModifiers.isHeld(EmulatedModifiers.Modifier.SHIFT);
	}

	@ModifyReturnValue(method = "hasControlDown", at = @At("RETURN"))
	private boolean emulateControl(boolean down) {
		return down || EmulatedModifiers.isHeld(EmulatedModifiers.Modifier.CONTROL);
	}

	@ModifyReturnValue(method = "hasAltDown", at = @At("RETURN"))
	private boolean emulateAlt(boolean down) {
		return down || EmulatedModifiers.isHeld(EmulatedModifiers.Modifier.ALT);
	}
}
