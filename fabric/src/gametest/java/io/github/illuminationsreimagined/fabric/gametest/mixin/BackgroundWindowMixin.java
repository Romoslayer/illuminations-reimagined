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
package io.github.illuminationsreimagined.fabric.gametest.mixin;

import com.mojang.blaze3d.platform.Window;
import io.github.illuminationsreimagined.IlluminationsReimagined;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Game-test client only: the game window is never shown and never takes focus (it still renders, and screenshots read
 * the game's own framebuffer). Each hook exists on some versions only: SDL on 26.3 and 26.4, GLFW on 26.2.
 */
@Mixin(Window.class)
abstract class BackgroundWindowMixin {
    private static final long SDL_WINDOW_HIDDEN = 0x8L;

    // 26.3: the window flags vanilla passes to SDL (resizable, high pixel density). Nothing in vanilla shows it later.
    // 26.4 already creates it hidden and shows it later (see below).
    @ModifyArg(method = "createWindow", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"), index = 3, require = 0)
    private long illuminations$hiddenSdlWindow(long flags) {
        IlluminationsReimagined.LOGGER.info("[background] game window is hidden and will not take focus");
        return flags | SDL_WINDOW_HIDDEN;
    }

    // 26.4: the window is created hidden and shown from Minecraft's start-up through this method; skip it.
    @Inject(method = "show", at = @At("HEAD"), cancellable = true, require = 0)
    private void illuminations$stayHidden(CallbackInfo ci) {
        IlluminationsReimagined.LOGGER.info("[background] game window stays hidden");
        ci.cancel();
    }

    // Vanilla's static createGlfwWindow, which the game-test client creates its window with on GLFW versions.
    @Inject(method = "createGlfwWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow"), require = 0)
    private static void illuminations$noFocusOnShow(CallbackInfoReturnable<Long> cir) {
        // Never shown (GLFW_VISIBLE), not focused when created (GLFW_FOCUSED) nor when shown (GLFW_FOCUS_ON_SHOW).
        // Called by reflection: 26.3 has no GLFW to compile against, and this hook never runs there.
        try {
            java.lang.reflect.Method hint = Class.forName("org.lwjgl.glfw.GLFW").getMethod("glfwWindowHint", int.class, int.class);
            hint.invoke(null, 0x00020004, 0);
            hint.invoke(null, 0x00020001, 0);
            hint.invoke(null, 0x0002000C, 0);
            IlluminationsReimagined.LOGGER.info("[background] game window is hidden and will not take focus");
        } catch (ReflectiveOperationException e) {
            IlluminationsReimagined.LOGGER.warn("[background] could not stop the game window taking focus", e);
        }
    }
}
