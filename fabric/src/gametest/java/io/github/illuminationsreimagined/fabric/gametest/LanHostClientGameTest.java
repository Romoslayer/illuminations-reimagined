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
package io.github.illuminationsreimagined.fabric.gametest;

import io.github.illuminationsreimagined.IlluminationsReimagined;
import io.github.illuminationsreimagined.config.IlluminationsConfig;
import io.github.illuminationsreimagined.particle.ParticleTracker;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;

/**
 * Opt-in LAN host for a multiplayer check (run with {@code -PlanHost}): opens a night-time world to LAN on port
 * {@value #PORT} without authentication (test accounts are offline; an unusual port, since other projects' test servers may hold the usual ones) and keeps it
 * open for a while, so a second client
 * (a production install with the release jar) can join with {@code --quickPlayMultiplayer 127.0.0.1:47213}. The mod on
 * that client sees the world only through the network. Passes once a second player has joined.
 * Written for 26.4, whose {@code publishServer} takes a {@code MultiplayerScope} (called by reflection, so the test
 * still compiles on 26.2 and 26.3).
 */
public class LanHostClientGameTest implements FabricClientGameTest {
    static final int PORT = 47213;
    private static final int WAIT_TICKS = 20 * 150;

    @Override
    public void runTest(ClientGameTestContext context) {
        TestAudio.mute(context);
        if (!Boolean.getBoolean("illuminations_reimagined.lanHost")) {
            return;
        }
        context.runOnClient(client -> IlluminationsConfig.resetToDefaults());
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            TestServerContext server = world.getServer();
            server.runCommand("time set midnight");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            // A few block sources next to spawn, so the joiner has more than fireflies to see.
            BlockPos p = context.computeOnClient(client -> client.player.blockPosition());
            for (int i = 0; i < 3; i++) {
                server.runCommand(String.format("setblock %d %d %d chorus_flower", p.getX() + 3 + i * 2, p.getY(), p.getZ() + 3));
            }
            server.runOnServer(s -> s.setUsesAuthentication(false));
            boolean published = server.computeOnServer(LanHostClientGameTest::publish);
            IlluminationsReimagined.LOGGER.info("[lan] published on port {}: {}", PORT, published);
            if (!published) {
                throw new AssertionError("Expected: the world opens to LAN (is port " + PORT + " in use?)");
            }
            int mostPlayers = 1;
            for (int t = 0; t < WAIT_TICKS; t += 100) {
                context.waitTicks(100);
                int players = server.computeOnServer(s -> s.getPlayerCount());
                mostPlayers = Math.max(mostPlayers, players);
                IlluminationsReimagined.LOGGER.info("[lan] players {}, host sees {}", players,
                        context.computeOnClient(client -> ParticleTracker.describe()));
                if (mostPlayers > 1 && players == 1) {
                    break; // the joiner has been and gone
                }
            }
            if (mostPlayers < 2) {
                throw new AssertionError("Expected: a second client joins the LAN world");
            }
            IlluminationsReimagined.LOGGER.info("[lan] OK: a second client joined the LAN world");
        }
    }

    /** {@code IntegratedServer.publishServer(MultiplayerScope.LAN, false, PORT)} on 26.4. */
    private static boolean publish(net.minecraft.server.MinecraftServer server) {
        try {
            for (java.lang.reflect.Method m : server.getClass().getMethods()) {
                Class<?>[] types = m.getParameterTypes();
                if (m.getName().equals("publishServer") && types.length == 3 && types[0].isEnum()) {
                    Object lan = Enum.valueOf(types[0].asSubclass(Enum.class), "LAN");
                    boolean ok = (boolean) m.invoke(server, lan, false, PORT);
                    IlluminationsReimagined.LOGGER.info("[lan] publishServer returned {}", ok);
                    return ok;
                }
            }
            IlluminationsReimagined.LOGGER.warn("[lan] no publishServer(MultiplayerScope, boolean, int) here");
        } catch (ReflectiveOperationException | RuntimeException e) {
            IlluminationsReimagined.LOGGER.warn("[lan] publishing failed", e);
        }
        return false;
    }
}
