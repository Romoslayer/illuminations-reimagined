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
package io.github.illuminationsreimagined.particle;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Quaternionf;

/**
 * Where an {@link AmbientParticle} draws its quads. Each Minecraft generation's particle base class supplies one, so
 * the particles' own drawing choices (a second sprite, lying flat) are written once for every version.
 */
@FunctionalInterface
public interface QuadDrawer {
    /**
     * One camera-relative quad.
     *
     * @param rotation the quad's orientation (normally facing the camera)
     * @param x        centre, relative to the camera
     */
    void quad(Quaternionf rotation, float x, float y, float z, float size, TextureAtlasSprite sprite,
              float alpha, float red, float green, float blue);
}
