/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.platform.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.platform.client.events.*;
import dev.isxander.controlify.impl.platform.client.resource.ControlifyReloadListener;
import dev.isxander.controlify.impl.action.proxy.EmulatedModifiers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.function.Function;

public interface PlatformClientUtilImpl {
	void registerClientTickStarted(TickEvent event);

	void registerClientTickEnded(TickEvent event);

	void registerClientStopping(LifecycleEvent event);

	void registerClientDisconnected(DisconnectedEvent event);

	void registerClientTagsUpdated(LifecycleEvent event);

	void registerAssetReloadListener(ControlifyReloadListener reloadListener);

	void registerBuiltinResourcePack(Identifier id, Component displayName);

	void addHudLayer(Identifier id, HudRenderLayer renderLayer);

	void registerPostScreenRender(ScreenRenderEvent event);

	Collection<KeyMapping> getModdedKeyMappings();

	/// Announces a key or mouse button change to the mod loader's in-game input listeners,
	/// without the game itself reacting to it. A no-op where the loader has no such event.
	/// `modifiers` are the modifier bits the event carries.
	void postInputEvent(InputConstants.Key key, int modifiers, boolean pressed);

	/// The modifier keys that must be held for the loader to count this mapping as pressed.
	/// Empty where the loader has no modifiers on key mappings.
	Set<EmulatedModifiers.Modifier> keyModifiers(KeyMapping keyMapping);

	<I, O> void setupClientsideHandshake(
			Identifier handshakeId,
			StreamCodec<FriendlyByteBuf, I> clientBoundCodec,
			StreamCodec<FriendlyByteBuf, O> serverBoundCodec,
			Function<I, O> handshakeHandler
	);

	CreativeTabHelper createCreativeTabHelper(CreativeModeInventoryScreen creativeScreen);

	@Nullable ScreenRectangle peekScissorStack(GuiGraphicsExtractor graphics);

	void submitGuiElement(GuiGraphicsExtractor graphics, GuiElementRenderState guiElement);

	<T> boolean isInWithLocalFallback(TagKey<T> tagKey, Holder<T> holder);
}
