/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.guide;

import dev.isxander.controlify.api.input.LogicalInput;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.action.ActionDispatcher;
import dev.isxander.controlify.impl.action.ActionImpl;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.gui.font.InputFontMapper;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/// Lists the chords the held modifier buttons can complete, so they do not have to be memorised.
/// Shown in game and over screens, after the modifier has been held for a moment.
public final class ChordOverlay {
	/// Long enough that a chord pressed from memory never flashes the list.
	private static final long SHOW_DELAY_NANOS = 250_000_000L;
	/// Actions named per chord before the rest are summarised.
	private static final int MAX_NAMES = 2;
	private static final int MARGIN = 6;
	private static final int PADDING = 4;
	private static final int ROW_HEIGHT = 12;
	private static final int COLUMN_GAP = 10;
	private static final int BACKGROUND = 0xB0000000;

	private final Minecraft minecraft;
	private long heldSinceNanos = -1L;

	public ChordOverlay(Minecraft minecraft) {
		this.minecraft = minecraft;
	}

	/// The in-game HUD pass, which also runs behind an open screen and must stay out of its way.
	public void extractHudRenderState(GuiGraphicsExtractor graphics, ControllerImpl controller) {
		//? if >=26.2 {
		boolean hideGui = minecraft.gui.hud.isHidden();
		//?} else {
		//boolean hideGui = minecraft.options.hideGui;
		//?}
		if (MinecraftUtil.getScreen() == null && !hideGui) {
			this.extractRenderState(graphics, controller);
		}
	}

	public void extractRenderState(GuiGraphicsExtractor graphics, ControllerImpl controller) {
		ActionDispatcher dispatcher = controller.input().actionDispatcher();
		List<ActionDispatcher.ChordHint> hints = controller.settings().generic.guide.showChordOverlay
				? dispatcher.chordHints()
				: List.of();
		if (hints.isEmpty()) {
			this.heldSinceNanos = -1L;
			return;
		}
		long now = System.nanoTime();
		if (this.heldSinceNanos == -1L) {
			this.heldSinceNanos = now;
		}
		if (now - this.heldSinceNanos < SHOW_DELAY_NANOS) {
			return;
		}

		Font font = this.minecraft.font;
		Identifier glyphs = controller.info().type().id();
		InputFontMapper fontMapper = Controlify.instance().inputFontMapper();

		MutableComponent title = Component.empty();
		for (Identifier modifier : dispatcher.heldChordModifiers()) {
			title.append(fontMapper.getComponentFromInput(glyphs, new LogicalInput.Single(modifier))).append(" + ");
		}
		title.append(Component.literal("...").withStyle(ChatFormatting.GRAY));

		List<Component> rows = new ArrayList<>(hints.size());
		for (ActionDispatcher.ChordHint hint : hints) {
			rows.add(Component.empty()
					.append(fontMapper.getComponentFromInput(glyphs, new LogicalInput.Single(hint.chord().trigger())))
					.append(" ")
					.append(describe(hint.actions())));
		}

		// Fill columns top to bottom, adding columns rather than running off the screen.
		int availableHeight = graphics.guiHeight() - 2 * (MARGIN + PADDING) - ROW_HEIGHT;
		int rowsPerColumn = Math.max(1, availableHeight / ROW_HEIGHT);
		int columns = (rows.size() + rowsPerColumn - 1) / rowsPerColumn;
		rowsPerColumn = (rows.size() + columns - 1) / columns;

		int[] columnWidths = new int[columns];
		for (int i = 0; i < rows.size(); i++) {
			columnWidths[i / rowsPerColumn] = Math.max(columnWidths[i / rowsPerColumn], font.width(rows.get(i)));
		}
		int contentWidth = COLUMN_GAP * (columns - 1);
		for (int width : columnWidths) {
			contentWidth += width;
		}
		contentWidth = Math.max(contentWidth, font.width(title));
		int contentHeight = ROW_HEIGHT * (1 + rowsPerColumn);

		int left = MARGIN;
		int top = Math.max(MARGIN, (graphics.guiHeight() - contentHeight) / 2 - PADDING);
		graphics.fill(left, top, left + contentWidth + 2 * PADDING, top + contentHeight + 2 * PADDING, BACKGROUND);

		int x = left + PADDING;
		int y = top + PADDING;
		graphics.text(font, title, x, y + 2, 0xFFFFFFFF, false);
		for (int i = 0; i < rows.size(); i++) {
			int column = i / rowsPerColumn;
			if (i > 0 && i % rowsPerColumn == 0) {
				x += columnWidths[column - 1] + COLUMN_GAP;
			}
			graphics.text(font, rows.get(i), x, y + ROW_HEIGHT * (1 + i % rowsPerColumn) + 2, 0xFFFFFFFF, false);
		}
	}

	private static Component describe(List<ActionImpl> actions) {
		MutableComponent names = Component.empty();
		for (int i = 0; i < Math.min(actions.size(), MAX_NAMES); i++) {
			if (i > 0) {
				names.append(", ");
			}
			names.append(actions.get(i).spec().name());
		}
		if (actions.size() > MAX_NAMES) {
			names.append(Component.literal(" +" + (actions.size() - MAX_NAMES)).withStyle(ChatFormatting.GRAY));
		}
		return names;
	}
}
