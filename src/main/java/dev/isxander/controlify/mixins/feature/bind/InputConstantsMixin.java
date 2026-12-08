/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.bind;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.proxy.EmulatedModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Reports the modifier keys held for a key mapping pressed from a controller as down.
///
/// This is the lowest point every "is this key held" check passes through: the game's own
/// modifier checks, the mod loader's, and those of key mapping libraries that ask about the
/// modifier keys themselves.
@Mixin(InputConstants.class)
public class InputConstantsMixin {
	@ModifyReturnValue(method = "isKeyDown", at = @At("RETURN"))
	private static boolean emulateModifier(boolean down, @Local(argsOnly = true, name = "key") int key) {
		return down || EmulatedModifiers.isKeyHeld(key);
	}
}
