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
package io.github.illuminationsreimagined.neoforge;

import io.github.illuminationsreimagined.IlluminationsReimagined;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** NeoForge entry point (Minecraft 1.20.x: NeoForge 47.1, a fork of Forge 47 that keeps its packages). The mod is client-only; on a dedicated server it loads but does nothing. */
@Mod(IlluminationsReimagined.MOD_ID)
public final class IlluminationsReimaginedNeoForge {
    public IlluminationsReimaginedNeoForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            IlluminationsReimaginedNeoForgeClient.init(FMLJavaModLoadingContext.get());
        }
    }
}
