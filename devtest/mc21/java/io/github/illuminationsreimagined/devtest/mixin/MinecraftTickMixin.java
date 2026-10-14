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
package io.github.illuminationsreimagined.devtest.mixin;

import io.github.illuminationsreimagined.devtest.DevTest;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dev test runs only: drives {@link DevTest} at the end of every client tick, on any loader. */
@Mixin(Minecraft.class)
abstract class MinecraftTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void illuminations$devTest(CallbackInfo ci) {
        if (DevTest.ENABLED) {
            DevTest.tick((Minecraft) (Object) this);
        }
    }
}
