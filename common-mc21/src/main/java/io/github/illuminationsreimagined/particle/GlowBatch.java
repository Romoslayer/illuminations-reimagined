/*
 * Illuminations Reimagined - an unofficial continuation of Illuminations
 * Copyright (C) 2026 Romoslayer
 * Portions derived from Illuminations, Copyright (C) 2021 Ladysnake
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
package io.github.illuminationsreimagined.particle;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * The light-giving particles' quads (Minecraft 1.21.x), drawn with the glowing entity render type the spirits' heads use,
 * so shader packs give them bloom as on 26.x. Without shaders they look as they would as ordinary particles. The quads
 * of one particle pass are gathered into a single batch, drawn when the pass ends (see ParticleEngineMixin).
 *
 * <p>The mod draws through its own buffers, not the game's shared entity buffers: Iris replaces those with buffers
 * that are only drawn with the rest of the entities, so on 1.20.1 spirits and light particles drawn into them during
 * the particle pass never appeared with a shader pack on. Spirits use these buffers too, so the draw order is kept.</p>
 */
public final class GlowBatch {
    private static final int INITIAL_BUFFER_SIZE = 1 << 18;
    private static MultiBufferSource.BufferSource buffers;

    private GlowBatch() {
    }

    private static RenderType renderType() {
        return RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_PARTICLES);
    }

    /** The mod's own buffers (one shared buffer, so drawing something else first draws the batch so far). */
    static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) {
            buffers = MultiBufferSource.immediate(new ByteBufferBuilder(INITIAL_BUFFER_SIZE));
        }
        return buffers;
    }

    static VertexConsumer buffer() {
        return buffers().getBuffer(renderType());
    }

    /** Draws the quads gathered so far (nothing if there are none). */
    public static void draw() {
        buffers().endBatch(renderType());
    }
}
