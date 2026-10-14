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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a spirit as its 3D head (Minecraft 1.21.x). Spirits use the CUSTOM particle render type and draw their model
 * through the entity buffers, as vanilla's elder guardian particle does (and as the original Illuminations drew its
 * wisps); the result matches the 26.x render group.
 */
final class SpiritRenderer {
    private SpiritRenderer() {
    }

    static void render(WanderingSpiritParticle particle, Camera camera, float partialTick) {
        Vec3 cam = camera.getPosition();
        Vec3 pos = particle.renderPosition(partialTick);
        PoseStack poseStack = new PoseStack();
        poseStack.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        // Face the direction of travel, like the original model did.
        poseStack.mulPose(Axis.YP.rotationDegrees(particle.renderYaw(partialTick) - 180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(particle.renderPitch(partialTick)));
        // Flip X and Y (a 180-degree turn about Z, as vanilla does for mob models) so the skin is not mirrored.
        poseStack.scale(-0.5F, -0.5F, 0.5F);
        poseStack.translate(0.0F, -1.0F, 0.0F);
        ResourceLocation skin = Sprites.skin(particle.skin());
        RenderType renderType = particle.glowingModel() ? RenderType.entityTranslucentEmissive(skin) : RenderType.entityTranslucent(skin);
        int color = FastColor.ARGB32.colorFromFloat(particle.renderAlpha(), 1.0F, 1.0F, 1.0F);
        MultiBufferSource.BufferSource buffers = GlowBatch.buffers();
        SpiritModel.root().render(poseStack, buffers.getBuffer(renderType), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        buffers.endBatch(renderType);
    }
}
