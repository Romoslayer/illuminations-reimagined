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
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The few Minecraft calls the shared code needs that differ between API generations (this is the 1.20.x one; see the
 * 26.x copy for the contract). Everything here behaves the same on every generation.
 */
public final class Compat {
    private Compat() {
    }

    /** The dimension's ID, e.g. {@code minecraft:the_end}. */
    public static String dimensionId(Level level) {
        return level.dimension().location().toString();
    }

    /** An ID in its normal form ({@code the_end} becomes {@code minecraft:the_end}), or null if it is not a valid ID. */
    public static @Nullable String normalizeId(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id.trim());
        return parsed == null ? null : parsed.toString();
    }

    public static TagKey<Biome> biomeTag(String namespace, String path) {
        return TagKey.create(Registries.BIOME, new ResourceLocation(namespace, path));
    }

    /** Lowest block Y in the level. */
    public static int minY(Level level) {
        return level.getMinBuildHeight();
    }

    /** One above the highest block Y in the level. */
    public static int maxY(Level level) {
        return level.getMaxBuildHeight();
    }

    /** Daytime: vanilla's "sky is bright" test (false in fixed-time dimensions). */
    public static boolean isBrightOutside(Level level) {
        return level.isDay();
    }

    /** The time of day in ticks, which drives the sun. */
    public static long timeOfDay(Level level) {
        return level.getDayTime();
    }

    public static boolean isUndead(LivingEntity entity) {
        // 1.20.x has no undead entity tag yet (added in 1.20.5); the mob type is the same test.
        return entity.getMobType() == MobType.UNDEAD;
    }

    public static Vec3 cameraPosition() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /** A ray along which blocks (not fluids) stop line of sight. */
    public static ClipContext clipBlocks(Vec3 from, Vec3 to) {
        // 1.20.x needs an entity here (null crashes); the block shapes ignore it, exactly as with the newer versions'
        // empty collision context.
        Entity entity = Minecraft.getInstance().cameraEntity;
        return new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity) {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
                return ClipContext.Block.COLLIDER.get(state, level, pos, CollisionContext.empty());
            }
        };
    }

    public static SoundEvent soulEscape() {
        return SoundEvents.SOUL_ESCAPE;
    }

    public static SoundEvent woodBreak() {
        return SoundEvents.WOOD_BREAK;
    }

    public static SoundEvent soulSandBreak() {
        return SoundEvents.SOUL_SAND_BREAK;
    }

    /** False while the world is frozen with /tick freeze (particles do not tick then). */
    public static boolean runsNormally(Level level) {
        // 1.20.x has no /tick freeze.
        return true;
    }
}
