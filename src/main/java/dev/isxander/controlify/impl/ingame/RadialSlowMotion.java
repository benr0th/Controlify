/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.ingame;

import dev.isxander.controlify.impl.gui.screen.RadialMenuScreen;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.slowmotion.MinecraftServerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/// Slows the game down while a radial menu that asks for it is open, and eases it back
/// to speed when the menu closes.
///
/// Only an unpublished singleplayer world is slowed: the tick rate is changed on the
/// integrated server, which tells the client, so both sides stay in step. Everything
/// here is timed in real time, since game time is the thing being stretched.
public final class RadialSlowMotion {
	/// Game speed with the menu fully open, as a fraction of the speed before it opened.
	private static final float SLOWEST_SPEED = 0.25f;
	private static final float SECONDS_TO_SLOW = 0.25f;
	private static final float SECONDS_TO_RESUME = 0.4f;
	/// Smallest tick rate change worth telling the server about mid-ramp.
	private static final float MIN_RATE_STEP = 0.1f;

	/// 0 at normal speed, 1 at the slowest.
	private static float progress;
	private static float normalRate;
	private static float sentRate;
	private static long lastUpdateNanos;
	private static @Nullable IntegratedServer slowedServer;

	private RadialSlowMotion() {
	}

	/// Called once per frame.
	public static void update() {
		Minecraft minecraft = Minecraft.getInstance();

		long now = System.nanoTime();
		// capped so a long hitch cannot skip the whole ramp
		float seconds = lastUpdateNanos == 0 ? 0f : Math.min((now - lastUpdateNanos) / 1e9f, 0.1f);
		lastUpdateNanos = now;

		IntegratedServer server = minecraft.getSingleplayerServer();
		if (slowedServer != null && (server != slowedServer || minecraft.level == null)) {
			// the world was left mid-effect, so there is nothing to ease back
			send(slowedServer, normalRate);
			slowedServer = null;
			progress = 0f;
		}

		boolean wanted = server != null
				&& minecraft.level != null
				&& !server.isPublished()
				&& MinecraftUtil.getScreen() instanceof RadialMenuScreen radial
				&& radial.slowsTime();

		if (slowedServer == null) {
			if (!wanted || minecraft.level.tickRateManager().isFrozen()) {
				return;
			}
			// the client's copy of the rate, which is safe to read from this thread
			normalRate = minecraft.level.tickRateManager().tickrate();
			sentRate = normalRate;
			slowedServer = server;
		}

		progress = Mth.clamp(progress + (wanted ? seconds / SECONDS_TO_SLOW : -seconds / SECONDS_TO_RESUME), 0f, 1f);
		float eased = progress * progress * (3f - 2f * progress);
		float rate = normalRate * Mth.lerp(eased, 1f, SLOWEST_SPEED);

		boolean atEnd = progress == 0f || progress == 1f;
		if (rate != sentRate && (atEnd || Math.abs(rate - sentRate) >= MIN_RATE_STEP)) {
			send(slowedServer, rate);
		}
		if (progress == 0f) {
			slowedServer = null;
		}
	}

	private static void send(IntegratedServer server, float rate) {
		sentRate = rate;
		server.execute(() -> {
			// A lower tick rate makes the server pull its next autosave forward, and it
			// never pushes it back, so every use of the menu would bring on an early save.
			var autosave = (MinecraftServerAccessor) server;
			int ticksUntilAutosave = autosave.controlify$getTicksUntilAutosave();
			server.tickRateManager().setTickRate(rate);
			autosave.controlify$setTicksUntilAutosave(ticksUntilAutosave);
		});
	}
}
