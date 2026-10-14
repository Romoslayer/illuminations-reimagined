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
package io.github.illuminationsreimagined.forge.devpreview.mixin;

import com.mojang.blaze3d.platform.Window;
import io.github.illuminationsreimagined.IlluminationsReimagined;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dev test runs only: the game window must not take focus when it appears. GLFW versions (26.2) get the hint here;
 * SDL versions (26.3) read SDL_WINDOW_ACTIVATE_WHEN_SHOWN=0 from the environment instead, so this may find nothing.
 */
@Mixin(Window.class)
abstract class BackgroundWindowMixin {
    // Vanilla's static createGlfwWindow, which Forge's window handler calls back into when its early window is off.
    @Inject(method = "createGlfwWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow"), require = 0)
    private static void illuminations$noFocusOnShow(CallbackInfoReturnable<Long> cir) {
        // Not focused when created, nor when shown.
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        IlluminationsReimagined.LOGGER.info("[background] game window will not take focus");
    }
}
