/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.compat.kuma;

import dev.isxander.controlify.impl.action.proxy.EmulatedModifiers;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.client.KeyMapping;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/// Reads key modifiers from Kuma, the key mapping library bundled with Balm.
///
/// Kuma keeps the modifier of a key mapping it manages, such as the Alt in Alt+C, in its own
/// field and clears the mod loader's, so the loader reports such a mapping as having none.
/// Kuma is reached by reflection since it is optional and its classes are added to every key mapping.
public final class KumaCompat {
	private static final @Nullable Method GET_MODIFIERS;
	private static final @Nullable Method AS_LIST;
	private static boolean failed;

	static {
		Method getModifiers = null;
		Method asList = null;
		try {
			getModifiers = Class.forName("net.blay09.mods.kuma.api.KumaKeyMapping").getMethod("kuma$getModifiers");
			asList = Class.forName("net.blay09.mods.kuma.api.KeyModifiers").getMethod("asList");
		} catch (ReflectiveOperationException | LinkageError e) {
			// Kuma is not installed, or is a version without these methods.
		}
		GET_MODIFIERS = getModifiers;
		AS_LIST = asList;
	}

	/// The modifiers Kuma requires for this mapping; empty when Kuma is absent or has none for it.
	/// Kuma also allows any key as a custom modifier, which is not covered.
	public static Set<EmulatedModifiers.Modifier> modifiers(KeyMapping keyMapping) {
		if (GET_MODIFIERS == null || AS_LIST == null || failed
				|| !GET_MODIFIERS.getDeclaringClass().isInstance(keyMapping)) {
			return Set.of();
		}
		try {
			Object modifiers = GET_MODIFIERS.invoke(keyMapping);
			if (modifiers == null) {
				return Set.of();
			}
			Set<EmulatedModifiers.Modifier> result = EnumSet.noneOf(EmulatedModifiers.Modifier.class);
			for (Object modifier : (List<?>) AS_LIST.invoke(modifiers)) {
				switch (((Enum<?>) modifier).name()) {
					case "SHIFT" -> result.add(EmulatedModifiers.Modifier.SHIFT);
					case "CONTROL" -> result.add(EmulatedModifiers.Modifier.CONTROL);
					case "ALT" -> result.add(EmulatedModifiers.Modifier.ALT);
					default -> {}
				}
			}
			return result;
		} catch (ReflectiveOperationException | RuntimeException e) {
			failed = true;
			CUtil.LOGGER.error("Could not read key modifiers from Kuma; its modified key mappings will not work from a controller", e);
			return Set.of();
		}
	}

	private KumaCompat() {
	}
}
