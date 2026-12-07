/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.radial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record RadialIcon(Content content, @Nullable Component overlay) {
	public static final RadialIcon EMPTY = new RadialIcon(new Empty(), null);

	public static final Codec<RadialIcon> CODEC = Definition.CODEC.flatXmap(
			Definition::toRadialIcon,
			RadialIcon::toDefinition
	);

	public static RadialIcon model(Identifier model, boolean enchantGlint) {
		return new RadialIcon(new Model(model, enchantGlint), null);
	}

	public static RadialIcon model(Identifier model) {
		return model(model, false);
	}

	/// An icon that draws a real item stack, exactly as an inventory slot would.
	public static RadialIcon stack(ItemStack stack) {
		return new RadialIcon(new Stack(stack.copyWithCount(1)), null);
	}

	public static RadialIcon texture(Identifier texture) {
		return new RadialIcon(new Texture(texture), null);
	}

	public RadialIcon withOverlay(Component overlay) {
		return new RadialIcon(content, overlay);
	}

	private static DataResult<Definition> toDefinition(RadialIcon icon) {
		return switch (icon.content()) {
			case Model model -> DataResult.success(new Definition(
					Optional.of(model),
					Optional.empty(),
					Optional.ofNullable(icon.overlay())
			));
			case Texture texture -> DataResult.success(new Definition(
					Optional.empty(),
					Optional.of(texture),
					Optional.ofNullable(icon.overlay())
			));
			default -> DataResult.error(() -> "Only model and texture radial icons can be serialized");
		};
	}

	public sealed interface Content permits Empty, Model, Stack, Texture {
	}

	public record Empty() implements Content {
	}

	public record Model(Identifier id, boolean enchantGlint) implements Content {
		public static final Codec<Model> CODEC = RecordCodecBuilder.<Model>create(instance -> instance.group(
				Identifier.CODEC.fieldOf("id").forGetter(Model::id),
				Codec.BOOL.optionalFieldOf("enchant_glint", false).forGetter(Model::enchantGlint)
		).apply(instance, Model::new))
				.withAlternative(Identifier.CODEC.xmap(id -> new Model(id, false), Model::id));
	}

	/// A real item stack. A mod's item model may read the stack it is drawn for, and can crash
	/// when handed its model on some other item, so an item's icon keeps the stack itself.
	/// Not serializable: it only exists for icons made at runtime.
	public record Stack(ItemStack stack) implements Content {
	}

	public record Texture(Identifier id) implements Content {
		public static final Codec<Texture> CODEC = Identifier.CODEC.xmap(Texture::new, Texture::id);
	}

	private record Definition(Optional<Model> model, Optional<Texture> texture, Optional<Component> overlay) {
		private static final Codec<Definition> CODEC = RecordCodecBuilder.<Definition>create(instance -> instance.group(
				Model.CODEC.optionalFieldOf("model").forGetter(Definition::model),
				Texture.CODEC.optionalFieldOf("texture").forGetter(Definition::texture),
				ComponentSerialization.CODEC.optionalFieldOf("overlay").forGetter(Definition::overlay)
		).apply(instance, Definition::new))
				.validate(def -> {
					if (def.model.isPresent() == def.texture.isPresent()) {
						return DataResult.error(() -> "Radial icon must define exactly one of 'model' or 'texture'");
					}
					return DataResult.success(def);
				});

		private DataResult<RadialIcon> toRadialIcon() {
			if (this.model.isPresent() == this.texture.isPresent()) {
				return DataResult.error(() -> "Radial icon must define exactly one of 'model' or 'texture'");
			}

			Content content = this.model.isPresent()
					? this.model.get()
					: this.texture.get();

			return DataResult.success(new RadialIcon(content, this.overlay.orElse(null)));
		}
	}
}
