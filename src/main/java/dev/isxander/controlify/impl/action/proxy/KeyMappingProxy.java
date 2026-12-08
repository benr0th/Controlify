/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import dev.isxander.controlify.impl.platform.client.PlatformClientUtil;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.utils.event.EventSink;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.action.KeyMappingHandle;
import dev.isxander.controlify.impl.action.ActionImpl;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/// Consumes an action's pulses and forwards its held state to explicitly registered key mappings.
final class KeyMappingProxy implements EventSink<ControllerImpl> {
	private final ActionAccessor action;
	private final Map<KeyMapping, Target> keyMappings = new LinkedHashMap<>();
	/// The modifiers held for each mapping that is down, as they were when it went down.
	private final Map<KeyMapping, Set<EmulatedModifiers.Modifier>> heldModifiers = new HashMap<>();
	private @Nullable ControllerImpl owner;
	private @Nullable Action ownedAction;
	private long actionResetVersion;
	/// A pulse alone (e.g. from the radial menu) only registers a click; keys the game polls with isDown,
	/// like sprint, also need to be held down for at least one game tick.
	private static final long PULSE_HOLD_NANOS = 100_000_000L;
	private long pulseHoldUntilNanos;

	KeyMappingProxy(ActionAccessor action) {
		this.action = action;
	}

	void addKeyMapping(KeyMapping keyMapping, Predicate<Controller> toggleCondition) {
		this.keyMappings.put(keyMapping, new Target(toggleCondition, new KeyMappingProxyState()));
	}

	@Override
	public void accept(@NonNull ControllerImpl controller) {
		Action resolvedAction = this.action.onOrNull(controller);
		Minecraft minecraft = Minecraft.getInstance();
		boolean enabled = controller.isActive()
				&& Controlify.instance().currentInputMode().isController()
				&& (minecraft.isWindowActive() || Controlify.instance().config().getSettings().globalSettings().outOfFocusInput);
		if (!enabled || resolvedAction == null) {
			if (resolvedAction != null) {
				resolvedAction.pulse().consumeAllPulses();
			}
			this.release(controller);
			return;
		}
		long resetVersion = ((ActionImpl) resolvedAction).state().resetVersion();
		if (this.owner != null && (this.owner != controller || this.ownedAction != resolvedAction
				|| this.actionResetVersion != resetVersion)) {
			this.release(this.owner);
		}
		this.owner = controller;
		this.ownedAction = resolvedAction;
		this.actionResetVersion = resetVersion;

		// Key mappings are not polled while a screen is open, so there the key itself is pressed.
		// Only for mod key mappings, which are the actions bound on screens.
		boolean modKeys = resolvedAction.spec().layers().contains(BuiltinActionLayers.ANY_SCREEN);
		boolean emulateKeys = modKeys && ScreenKeyEmulator.accepts(MinecraftUtil.getScreen());
		int pulses = 0;
		while (resolvedAction.pulse().consumePulse()) {
			if (emulateKeys) {
				List.copyOf(this.keyMappings.keySet()).forEach(ScreenKeyEmulator::tap);
				continue;
			}
			pulses++;
			for (KeyMapping keyMapping : this.keyMappings.keySet()) {
				((KeyMappingHandle) keyMapping).controlify$click();
			}
		}
		long now = System.nanoTime();
		boolean latchActive = !emulateKeys && resolvedAction.latch().isLatchActive();
		// Only a pulse with no latch behind it needs the extra hold; a span's own pulse already
		// comes with the latch, and extending that would keep the key down after the button is released.
		if (pulses > 0 && !latchActive) {
			this.pulseHoldUntilNanos = now + PULSE_HOLD_NANOS;
		}
		boolean sourceDown = latchActive || now - this.pulseHoldUntilNanos < 0;
		for (var entry : this.keyMappings.entrySet()) {
			var state = entry.getValue().state();
			boolean wasDown = state.isDown();
			state.update(entry.getValue().toggleCondition().test(controller), sourceDown, pulses);
			// A mapping such as Alt+C only counts as down while its modifier is held, so the
			// modifier is held for as long as the mapping is.
			if (!wasDown && state.isDown()) {
				Set<EmulatedModifiers.Modifier> modifiers = PlatformClientUtil.keyModifiers(entry.getKey());
				EmulatedModifiers.hold(modifiers);
				this.heldModifiers.put(entry.getKey(), modifiers);
			}
			Set<EmulatedModifiers.Modifier> modifiers = this.heldModifiers.getOrDefault(entry.getKey(), Set.of());
			if (wasDown || state.isDown()) {
				((KeyMappingHandle) entry.getKey()).controlify$setDown(state.isDown());
			}
			// Some mods only look at their key mappings when the loader reports an input, which
			// setting the mapping directly never causes.
			if (modKeys && !emulateKeys && wasDown != state.isDown()) {
				PlatformClientUtil.postInputEvent(((KeyMappingHandle) entry.getKey()).controlify$boundKey(),
						EmulatedModifiers.bits(modifiers), state.isDown());
			}
			if (!state.isDown()) {
				this.releaseModifiers(entry.getKey());
			}
		}
	}

	List<KeyMapping> keyMappings() {
		return List.copyOf(this.keyMappings.keySet());
	}

	void release(ControllerImpl controller) {
		if (this.owner != controller) {
			return;
		}
		for (var entry : this.keyMappings.entrySet()) {
			if (entry.getValue().state().isDown()) {
				((KeyMappingHandle) entry.getKey()).controlify$setDown(false);
			}
			entry.getValue().state().reset();
			this.releaseModifiers(entry.getKey());
		}
		this.owner = null;
		this.ownedAction = null;
		this.pulseHoldUntilNanos = 0L;
	}

	private void releaseModifiers(KeyMapping keyMapping) {
		Set<EmulatedModifiers.Modifier> modifiers = this.heldModifiers.remove(keyMapping);
		if (modifiers != null) {
			EmulatedModifiers.release(modifiers);
		}
	}

	private record Target(Predicate<Controller> toggleCondition, KeyMappingProxyState state) {
	}
}
