/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.compat.nodeworks;

import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import dev.isxander.controlify.api.screenop.ScreenopEvents;
import dev.isxander.controlify.api.screenop.SnapPoint;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/// Cursor snapping for the item grids of Nodeworks screens.
///
/// Nodeworks draws its own grids instead of using menu slots, so the usual slot snap points
/// do not cover them. Its classes are read by reflection, since the mod is optional and is
/// not a build dependency; anything that fails to resolve simply adds no snap points.
public final class NodeworksScreenBehaviours {
	private static final String PACKAGE = "damien.nodeworks.";
	private static final String GRID_CLASS = "damien.nodeworks.screen.widget.VirtualSlotGrid";
	/// Nodeworks lays every grid out in cells of this size.
	private static final int CELL = 18;
	private static final int SNAP_RANGE = 17;
	private static final ScreenBehaviour NONE = new ScreenBehaviour() {
	};

	private NodeworksScreenBehaviours() {
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void initialize() {
		ScreenopEvents.REGISTER_SCREEN_BEHAVIOURS.subscribeForever(registry ->
				registry.<AbstractContainerScreen<?>>register((Class) AbstractContainerScreen.class, context ->
						context.screen().getClass().getName().startsWith(PACKAGE)
								? new GridSnapBehaviour(context.screen())
								: NONE));
	}

	private static final class GridSnapBehaviour implements ScreenBehaviour {
		private final Screen screen;
		private final List<Field> gridFields = new ArrayList<>();
		private final Field craftX;
		private final Field craftY;
		private final Field craftingCollapsed;
		private final Field crystalSlotX;
		private final Field crystalSlotY;
		private Method gridX;
		private Method gridY;
		private Method gridCols;
		private Method gridRows;
		private boolean failed;

		private GridSnapBehaviour(Screen screen) {
			this.screen = screen;
			for (Class<?> type = screen.getClass(); type != null && type.getName().startsWith(PACKAGE); type = type.getSuperclass()) {
				for (Field field : type.getDeclaredFields()) {
					if (field.getType().getName().equals(GRID_CLASS) && field.trySetAccessible()) {
						this.gridFields.add(field);
					}
				}
			}
			this.craftX = field(screen, "craftX");
			this.craftY = field(screen, "craftY");
			this.craftingCollapsed = field(screen, "craftingCollapsed");
			this.crystalSlotX = field(screen, "crystalSlotX");
			this.crystalSlotY = field(screen, "crystalSlotY");
		}

		private static Field field(Screen screen, String name) {
			try {
				Field field = screen.getClass().getDeclaredField(name);
				return field.trySetAccessible() ? field : null;
			} catch (NoSuchFieldException e) {
				return null;
			}
		}

		@Override
		public void collectSnapPoints(Consumer<SnapPoint> output, Runnable next) {
			if (!this.failed) {
				try {
					this.collect(output);
				} catch (ReflectiveOperationException | RuntimeException e) {
					this.failed = true;
					CUtil.LOGGER.error("Could not read the grids of Nodeworks screen {}; the cursor will not snap to them",
							this.screen.getClass().getName(), e);
				}
			}
			next.run();
		}

		private void collect(Consumer<SnapPoint> output) throws ReflectiveOperationException {
			for (Field field : this.gridFields) {
				// Grids are created when the screen lays itself out, so they can be absent early on.
				Object grid = field.get(this.screen);
				if (grid == null) {
					continue;
				}
				if (this.gridX == null) {
					this.gridX = grid.getClass().getMethod("getX");
					this.gridY = grid.getClass().getMethod("getY");
					this.gridCols = grid.getClass().getMethod("getCols");
					this.gridRows = grid.getClass().getMethod("getRows");
				}
				cells(output, (int) this.gridX.invoke(grid), (int) this.gridY.invoke(grid),
						(int) this.gridCols.invoke(grid), (int) this.gridRows.invoke(grid));
			}
			// The inventory terminal's crafting grid and crystal slot are drawn by the screen itself.
			if (this.craftX != null && this.craftY != null
					&& (this.craftingCollapsed == null || !this.craftingCollapsed.getBoolean(this.screen))) {
				cells(output, this.craftX.getInt(this.screen), this.craftY.getInt(this.screen), 3, 3);
			}
			if (this.crystalSlotX != null && this.crystalSlotY != null) {
				int x = this.crystalSlotX.getInt(this.screen);
				int y = this.crystalSlotY.getInt(this.screen);
				// Left at the origin when the terminal has no crystal slot.
				if (x != 0 || y != 0) {
					cells(output, x, y, 1, 1);
				}
			}
		}

		private static void cells(Consumer<SnapPoint> output, int x, int y, int cols, int rows) {
			for (int row = 0; row < rows; row++) {
				for (int col = 0; col < cols; col++) {
					output.accept(new SnapPoint(x + col * CELL + CELL / 2, y + row * CELL + CELL / 2, SNAP_RANGE));
				}
			}
		}
	}
}
