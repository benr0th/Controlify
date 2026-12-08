/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import dev.isxander.controlify.mixins.feature.virtualmouse.MouseHandlerAccessor;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.KeyMappingHandle;
import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.controlify.impl.utils.KeyEvents;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.bind.KeyboardHandlerAccessor;
import net.minecraft.client.InputType;
import dev.isxander.controlify.impl.platform.client.PlatformClientUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import dev.isxander.controlify.compat.kuma.KumaCompat;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;

/// Presses a key mapping's key or mouse button on the open screen.
///
/// The game does not poll key mappings while a screen is open. Mods that react to their keys there,
/// such as recipe viewers and inventory sorters, compare the screen's key events against the mapping
/// instead, so the proxy has to produce one.
public final class ScreenKeyEmulator {
	/// Whether the open screen should receive emulated keys.
	/// Controlify's own screens and its config library read keys for other purposes, such as cancelling a bind capture.
	static boolean accepts(@Nullable Screen screen) {
		if (screen == null || Minecraft.getInstance().level == null) {
			return false;
		}
		String name = screen.getClass().getName();
		return !name.startsWith("dev.isxander.controlify.") && !name.startsWith("dev.isxander.yacl3.");
	}

	/// Whether the mapping has a key or mouse button to press at all.
	public static boolean canPress(InputConstants.Key key) {
		return !key.equals(InputConstants.UNKNOWN);
	}

	/// The key the mapping presses, with its modifiers, for showing to the player.
	/// A key mapping library may keep the modifier to itself, in which case the mapping's own
	/// name for its key leaves it out.
	public static Component describe(KeyMapping keyMapping) {
		Component name = keyMapping.getTranslatedKeyMessage();
		Set<EmulatedModifiers.Modifier> hidden = KumaCompat.modifiers(keyMapping);
		if (hidden.isEmpty()) {
			return name;
		}
		MutableComponent combined = Component.empty();
		for (EmulatedModifiers.Modifier modifier : hidden) {
			combined.append(Component.translatable("controlify.gui.bind.modifier." + modifier.name().toLowerCase(Locale.ROOT)))
					.append(" + ");
		}
		return combined.append(name);
	}

	/// Presses and releases the mapping's key or mouse button. Unbound mappings are skipped.
	/// A mouse button is clicked wherever the cursor is, as it would be by hand.
	static void tap(KeyMapping keyMapping) {
		InputConstants.Key key = ((KeyMappingHandle) keyMapping).controlify$boundKey();
		Minecraft minecraft = Minecraft.getInstance();
		Screen screen = MinecraftUtil.getScreen();
		if (!canPress(key) || !accepts(screen)) {
			return;
		}
		CUtil.LOGGER.debugLog("Pressing {} ({}) on {}", key.getName(), keyMapping.getName(), screen.getClass().getName());
		long window = minecraft.getWindow().handle();
		// Going through the input handlers also fires the mod loaders' screen input events.
		// They mark the keyboard or mouse as the last input used, which would change how the screen shows focus.
		InputType inputType = minecraft.getLastInputType();
		// A mapping such as Alt+C only matches while its modifier is held.
		Set<EmulatedModifiers.Modifier> modifiers = PlatformClientUtil.keyModifiers(keyMapping);
		int modifierBits = EmulatedModifiers.bits(modifiers);
		EmulatedModifiers.hold(modifiers);
		try {
			if (key.getType() == InputConstants.Type.MOUSE) {
				var mouse = (MouseHandlerAccessor) minecraft.mouseHandler;
				var button = new MouseButtonInfo(key.getValue(), modifierBits);
				mouse.controlify$invokeOnButton(window, button, InputConstants.PRESS);
				mouse.controlify$invokeOnButton(window, button, InputConstants.RELEASE);
			} else {
				var keyboard = (KeyboardHandlerAccessor) minecraft.keyboardHandler;
				KeyEvent event = KeyEvents.of(key.getValue(), 0, modifierBits);
				keyboard.controlify$keyPress(window, InputConstants.PRESS, event);
				keyboard.controlify$keyPress(window, InputConstants.RELEASE, event);
			}
		} finally {
			EmulatedModifiers.release(modifiers);
			minecraft.setLastInputType(inputType);
		}
	}

	private ScreenKeyEmulator() {
	}
}
