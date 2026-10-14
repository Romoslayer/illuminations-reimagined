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

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.illuminationsreimagined.compat.Compat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Base class for every particle spawned by the mod (Minecraft 1.21.x; the 26.x copy documents the shared contract).
 *
 * <p>Particles are constructed directly and handed to the particle engine through {@link ParticleTracker#spawn},
 * so nothing is added to the (synced) particle-type registry. This keeps the mod purely client-side on every loader
 * and on vanilla servers.</p>
 */
public abstract class AmbientParticle extends TextureSheetParticle {
    /** Reused scratch position for block queries during ticking; never handed out. */
    protected final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    /** Vanilla skips collision for moves this long or longer (squared), and so do we. */
    private static final double MAX_COLLISION_DISTANCE_SQ = 100.0 * 100.0;
    /**
     * Horizontal distance beyond which a particle is dropped (the player teleported or travelled away). Spawns reach about
     * 180 blocks out (a 50-block Gaussian around vanilla's 32-block display-tick area), so this sits just beyond that.
     */
    private static final double FAR_FROM_CAMERA = 192.0;
    private long lastTrackedTick;

    protected AmbientParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z);
        this.setSprite(sprite);
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
    }

    public abstract ParticleKind kind();

    final void markTracked(long tick) {
        this.lastTrackedTick = tick;
    }

    final long lastTrackedTick() {
        return this.lastTrackedTick;
    }

    @Override
    public void tick() {
        this.lastTrackedTick = ParticleTracker.currentTick();
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (!ParticleTracker.effectsEnabled(this.level)) {
            // Effects were switched off (globally or for this dimension): vanish quietly, without trails, bursts or sounds.
            this.remove();
            return;
        }
        if (this.age % 20 == 0 && this.isFarFromCamera()) {
            // The player moved away (teleport, fast travel): drop it instead of ticking it and counting it against the cap.
            this.remove();
            return;
        }
        this.tickAmbient();
    }

    private boolean isFarFromCamera() {
        Vec3 camera = Compat.cameraPosition();
        double dx = this.x - camera.x;
        double dz = this.z - camera.z;
        return dx * dx + dz * dz > FAR_FROM_CAMERA * FAR_FROM_CAMERA;
    }

    /** Per-tick behaviour. Previous-position bookkeeping has already been done. */
    protected abstract void tickAmbient();

    /** Light-giving particles, drawn with the glowing entity render type ({@link GlowBatch}) so shaders make them glow. */
    protected boolean glows() {
        return false;
    }

    /** Spirits are drawn as 3D heads ({@link SpiritRenderer}) instead of as a quad. */
    protected boolean drawsModel() {
        return false;
    }

    @Override
    public ParticleRenderType getRenderType() {
        // Spirits draw their own model, as vanilla's elder guardian particle does; light-giving particles draw into the
        // glowing batch. Both need the CUSTOM pass, the only one where a particle chooses how it is drawn.
        return this.drawsModel() || this.glows() ? ParticleRenderType.CUSTOM : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /**
     * Draws this particle's quad, as vanilla would. Particles override this to turn the quad (crystals lying flat) or
     * add a second sprite (the fireflies' white centre); the same override serves every Minecraft version.
     */
    protected void drawQuads(QuadDrawer drawer, Quaternionf rotation, float x, float y, float z, float partialTickTime) {
        drawer.quad(rotation, x, y, z, this.getQuadSize(partialTickTime), this.sprite, this.alpha, this.rCol, this.gCol, this.bCol);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTickTime) {
        if (this.drawsModel()) {
            SpiritRenderer.render((WanderingSpiritParticle) this, camera, partialTickTime);
            return;
        }
        // As vanilla's SingleQuadParticle: face the camera, then roll.
        Quaternionf rotation = new Quaternionf();
        this.getFacingCameraMode().setRotation(rotation, camera, partialTickTime);
        if (this.roll != 0.0F) {
            rotation.rotateZ(Mth.lerp(partialTickTime, this.oRoll, this.roll));
        }
        Vec3 cam = camera.getPosition();
        float x = (float) (Mth.lerp(partialTickTime, this.xo, this.x) - cam.x());
        float y = (float) (Mth.lerp(partialTickTime, this.yo, this.y) - cam.y());
        float z = (float) (Mth.lerp(partialTickTime, this.zo, this.z) - cam.z());
        int light = this.getLightColor(partialTickTime);
        boolean glowing = this.glows();
        VertexConsumer target = glowing ? GlowBatch.buffer() : buffer;
        this.drawQuads((r, qx, qy, qz, size, sprite, alpha, red, green, blue) ->
                        quad(target, glowing, r, qx, qy, qz, size, sprite, alpha, red, green, blue, light),
                rotation, x, y, z, partialTickTime);
    }

    /**
     * One quad, with the corners and texture coordinates vanilla's SingleQuadParticle uses. Glowing quads go to an entity
     * buffer, which also takes an overlay and a normal.
     */
    private static void quad(VertexConsumer buffer, boolean glowing, Quaternionf rotation, float x, float y, float z, float size,
                             TextureAtlasSprite sprite, float alpha, float red, float green, float blue, int light) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        vertex(buffer, glowing, rotation, x, y, z, 1.0F, -1.0F, size, u1, v1, alpha, red, green, blue, light);
        vertex(buffer, glowing, rotation, x, y, z, 1.0F, 1.0F, size, u1, v0, alpha, red, green, blue, light);
        vertex(buffer, glowing, rotation, x, y, z, -1.0F, 1.0F, size, u0, v0, alpha, red, green, blue, light);
        vertex(buffer, glowing, rotation, x, y, z, -1.0F, -1.0F, size, u0, v1, alpha, red, green, blue, light);
    }

    private static void vertex(VertexConsumer buffer, boolean glowing, Quaternionf rotation, float x, float y, float z, float cornerX, float cornerY,
                               float size, float u, float v, float alpha, float red, float green, float blue, int light) {
        Vector3f corner = new Vector3f(cornerX, cornerY, 0.0F).rotate(rotation).mul(size).add(x, y, z);
        if (glowing) {
            int color = FastColor.ARGB32.colorFromFloat(alpha, red, green, blue);
            buffer.addVertex(corner.x(), corner.y(), corner.z(), color, u, v, OverlayTexture.NO_OVERLAY, light, 0.0F, 1.0F, 0.0F);
            return;
        }
        buffer.addVertex(corner.x(), corner.y(), corner.z())
                .setUv(u, v)
                .setColor(red, green, blue, alpha)
                .setLight(light);
    }

    /**
     * {@link #move} without vanilla's collision latch. Vanilla stops a particle for good the first time a vertical
     * move is fully blocked, so anything that flies under its own power froze (and spirits spun on the spot) as soon as
     * it brushed a floor or ceiling. Particles that steer themselves use this instead.
     */
    protected void moveSteered(double dx, double dy, double dz) {
        double wantedX = dx;
        double wantedY = dy;
        double wantedZ = dz;
        if (this.hasPhysics && (dx != 0.0 || dy != 0.0 || dz != 0.0) && dx * dx + dy * dy + dz * dz < MAX_COLLISION_DISTANCE_SQ) {
            Vec3 allowed = Entity.collideBoundingBox(null, new Vec3(dx, dy, dz), this.getBoundingBox(), this.level, List.of());
            dx = allowed.x;
            dy = allowed.y;
            dz = allowed.z;
        }
        if (dx != 0.0 || dy != 0.0 || dz != 0.0) {
            this.setBoundingBox(this.getBoundingBox().move(dx, dy, dz));
            this.setLocationFromBoundingbox();
        }
        this.onGround = wantedY != dy && wantedY < 0.0;
        if (wantedX != dx) {
            this.xd = 0.0;
        }
        if (wantedZ != dz) {
            this.zd = 0.0;
        }
    }

    /** Ambient lights glow regardless of the surrounding light level. */
    @Override
    protected int getLightColor(float partialTickTime) {
        return LightTexture.FULL_BRIGHT;
    }

    protected BlockPos.MutableBlockPos at(double x, double y, double z) {
        return this.scratchPos.set(x, y, z);
    }

    /** Current position (used by tests and debugging tools). */
    public Vec3 currentPosition() {
        return new Vec3(this.x, this.y, this.z);
    }

    protected boolean isRemoved() {
        return this.removed;
    }
}
