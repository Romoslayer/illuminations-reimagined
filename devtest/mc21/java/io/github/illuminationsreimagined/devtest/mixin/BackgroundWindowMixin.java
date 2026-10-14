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
import com.mojang.blaze3d.platform.Window;
import io.github.illuminationsreimagined.IlluminationsReimagined;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dev test runs only: the game window is never shown and never takes focus. The window constructor resets GLFW's hints
 * and then creates the window (itself, or through Forge's / NeoForge's loader when their early window is off), so the
 * window hints set right after the reset apply on every loader. A redirect rather than an inject: Forge's upstream
 * Mixin does not allow injecting at a call inside a constructor.
 */
@Mixin(Window.class)
abstract class BackgroundWindowMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwDefaultWindowHints()V"))
    private void illuminations$noFocus() {
        GLFW.glfwDefaultWindowHints();
        // Never shown at all (it still renders, and screenshots read the game's own framebuffer), so it can neither take
        // focus nor appear in Alt+Tab or over a full-screen app. Also not focused, in case anything does show it.
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        IlluminationsReimagined.LOGGER.info("[background] game window is hidden and will not take focus");
    }
}
