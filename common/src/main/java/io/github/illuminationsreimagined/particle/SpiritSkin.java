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

/** The 3D spirits' skins ({@code textures/entity/<name>.png}); {@link Sprites#skin} turns one into a texture ID. */
public enum SpiritSkin {
    WILL_O_WISP("will_o_wisp"),
    PUMPKIN_SPIRIT("pumpkin_spirit"),
    POLTERGEIST("poltergeist");

    private final String name;

    SpiritSkin(String name) {
        this.name = name;
    }

    /** Path inside the mod's assets, e.g. {@code textures/entity/will_o_wisp.png}. */
    public String texturePath() {
        return "textures/entity/" + this.name + ".png";
    }
}
