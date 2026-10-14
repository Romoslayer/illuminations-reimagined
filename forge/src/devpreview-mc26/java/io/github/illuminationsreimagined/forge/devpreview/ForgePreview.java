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
package io.github.illuminationsreimagined.forge.devpreview;

import io.github.illuminationsreimagined.IlluminationsReimagined;
import io.github.illuminationsreimagined.config.IlluminationsConfig;
import io.github.illuminationsreimagined.particle.ChorusPetalParticle;
import io.github.illuminationsreimagined.particle.FireflyParticle;
import io.github.illuminationsreimagined.particle.ParticleTracker;
import io.github.illuminationsreimagined.particle.PoltergeistParticle;
import io.github.illuminationsreimagined.particle.PumpkinSpiritParticle;
import io.github.illuminationsreimagined.particle.WillOWispParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.util.function.BiFunction;

/**
 * Dev-only Forge visual check ({@code -PspiritPreview} with {@code -PquickPlayWorld} on {@code :forge:runClient}). Once
 * in the world it places spirits, fireflies and chorus petals in front of the camera at night, saves screenshots, then
 * opens the settings screen the way the Mods list's Config button does, saves one more and quits. Compiled in only with
 * the flag, so it is never in a release jar.
 */
@Mod.EventBusSubscriber(modid = IlluminationsReimagined.MOD_ID, value = Dist.CLIENT)
public final class ForgePreview {
    private static final boolean ENABLED = Boolean.getBoolean("illuminations_reimagined.spiritPreview");
    private static final int SETUP_TICK = 60;
    private static final int SPAWN_TICK = SETUP_TICK + 40;
    private static final int SHOTS = 4;
    private static final int CONFIG_TICK = SPAWN_TICK + 3 + SHOTS * 15 + 5;

    private static int ticksInWorld;
    private static BlockPos origin;

    private ForgePreview() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        IntegratedServer server = client.getSingleplayerServer();
        if (client.level == null || client.player == null || server == null) {
            return;
        }
        ticksInWorld++;
        if (ticksInWorld == SETUP_TICK) {
            IlluminationsConfig.resetToDefaults();
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
            origin = client.player.blockPosition().above(2);
            String[] commands = {"time set midnight", "gamerule advance_time false", "gamemode spectator @a",
                    String.format("tp @a %d %d %d -90 -10", origin.getX(), origin.getY(), origin.getZ())};
            server.execute(() -> {
                for (String command : commands) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
                }
            });
        } else if (ticksInWorld == SPAWN_TICK) {
            BlockPos p = origin;
            RandomSource r = client.level.getRandom();
            for (int i = 0; i < 3; i++) {
                ParticleTracker.spawn(new WillOWispParticle(client.level, p.getX() + 6 + i, p.getY() + 1, p.getZ() - 2 + i * 2));
            }
            ParticleTracker.spawn(new PumpkinSpiritParticle(client.level, p.getX() + 6, p.getY(), p.getZ() + 4));
            ParticleTracker.spawn(new PoltergeistParticle(client.level, p.getX() + 6, p.getY(), p.getZ() - 4));
            for (int i = 0; i < 20; i++) {
                ParticleTracker.spawn(FireflyParticle.create(client.level, p.getX() + 4 + r.nextDouble() * 6,
                        p.getY() - 2 + r.nextDouble() * 4, p.getZ() - 6 + r.nextDouble() * 12, 0xBFFF00));
            }
            for (int i = 0; i < 20; i++) {
                ParticleTracker.spawn(new ChorusPetalParticle(client.level, p.getX() + 5, p.getY() + 2, p.getZ(),
                        r.nextGaussian() * 0.05, r.nextGaussian() * 0.04 + 0.04, r.nextGaussian() * 0.05));
            }
        } else if (ticksInWorld > SPAWN_TICK && ticksInWorld < CONFIG_TICK) {
            int sinceSpawn = ticksInWorld - SPAWN_TICK;
            int shot = (sinceSpawn - 3) / 15;
            if ((sinceSpawn - 3) % 15 == 0 && shot < SHOTS) {
                IlluminationsReimagined.LOGGER.info("[forge-preview] shot {}: {}", shot, ParticleTracker.describe());
                grab(client, "effects_" + shot + ".png");
            }
        } else if (ticksInWorld == CONFIG_TICK) {
            // What the Mods list's Config button calls.
            BiFunction<Minecraft, Screen, Screen> factory = ModList.getModContainerById(IlluminationsReimagined.MOD_ID)
                    .flatMap(container -> ConfigScreenHandler.getScreenFactoryFor(container.getModInfo()))
                    .orElse(null);
            IlluminationsReimagined.LOGGER.info("[forge-preview] config screen factory registered: {}", factory != null);
            if (factory != null) {
                Screen screen = factory.apply(client, null);
                IlluminationsReimagined.LOGGER.info("[forge-preview] config screen: {}", screen.getClass().getName());
                client.gui.setScreen(screen);
            }
        } else if (ticksInWorld == CONFIG_TICK + 10) {
            grab(client, "config_screen.png");
        } else if (ticksInWorld == CONFIG_TICK + 20) {
            client.gui.setScreen(null);
            client.stop();
        }
    }

    private static void grab(Minecraft client, String name) {
        // Screenshot.grab saves into <dir>/screenshots and only creates that last folder itself.
        File dir = new File(System.getProperty("illuminations_reimagined.galleryDir", client.gameDirectory.getPath()), "forge-preview");
        dir.mkdirs();
        Screenshot.grab(dir, name, client.gameRenderer.mainRenderTarget(), 1,
                message -> IlluminationsReimagined.LOGGER.info("[forge-preview] {}", message.getString()));
    }
}
