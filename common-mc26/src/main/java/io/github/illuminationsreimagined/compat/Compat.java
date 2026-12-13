/*
 * Illuminations Reimagined - an unofficial continuation of Illuminations
 * Copyright (C) 2026 Romoslayer
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.illuminationsreimagined.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The few Minecraft calls the shared code needs that differ between API generations (this is the 26.x one; 1.21.x and
 * 1.20.x have their own copy with the same methods). Everything here behaves the same on every generation.
 */
public final class Compat {
    private Compat() {
    }

    /** The dimension's ID, e.g. {@code minecraft:the_end}. */
    public static String dimensionId(Level level) {
        return level.dimension().identifier().toString();
    }

    /** An ID in its normal form ({@code the_end} becomes {@code minecraft:the_end}), or null if it is not a valid ID. */
    public static @Nullable String normalizeId(String id) {
        Identifier parsed = Identifier.tryParse(id.trim());
        return parsed == null ? null : parsed.toString();
    }

    public static TagKey<Biome> biomeTag(String namespace, String path) {
        return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(namespace, path));
    }

    /** Lowest block Y in the level. */
    public static int minY(Level level) {
        return level.getMinY();
    }

    /** One above the highest block Y in the level. */
    public static int maxY(Level level) {
        return level.getMaxY();
    }

    /** Daytime: vanilla's "sky is bright" test (false in fixed-time dimensions). */
    public static boolean isBrightOutside(Level level) {
        return level.isBrightOutside();
    }

    /** The Overworld time of day in ticks, which drives the sun. */
    public static long timeOfDay(Level level) {
        return level.getOverworldClockTime();
    }

    public static boolean isUndead(LivingEntity entity) {
        return entity.typeHolder().is(EntityTypeTags.UNDEAD);
    }

    public static Vec3 cameraPosition() {
        return Minecraft.getInstance().gameRenderer.mainCamera().position();
    }

    /** A ray along which blocks (not fluids) stop line of sight. */
    public static ClipContext clipBlocks(Vec3 from, Vec3 to) {
        return new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
    }

    public static SoundEvent soulEscape() {
        return SoundEvents.SOUL_ESCAPE.value();
    }

    // Built from their IDs: 26.4 moved block sounds into sound sets (SoundEvents.WOOD_BREAK is gone), and the IDs are
    // the same on every 26.x version. Playing a sound only needs its ID.
    private static final SoundEvent WOOD_BREAK = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("minecraft", "block.wood.break"));
    private static final SoundEvent SOUL_SAND_BREAK = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("minecraft", "block.soul_sand.break"));

    public static SoundEvent woodBreak() {
        return WOOD_BREAK;
    }

    public static SoundEvent soulSandBreak() {
        return SOUL_SAND_BREAK;
    }

    /** False while the world is frozen with /tick freeze (particles do not tick then). */
    public static boolean runsNormally(Level level) {
        return level.tickRateManager().runsNormally();
    }
}
