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
package io.github.illuminationsreimagined.devtest;

import io.github.illuminationsreimagined.IlluminationsReimagined;
import io.github.illuminationsreimagined.client.IlluminationsConfigScreen;
import io.github.illuminationsreimagined.config.IlluminationsConfig;
import io.github.illuminationsreimagined.config.SeasonalMode;
import io.github.illuminationsreimagined.config.SpawnRate;
import io.github.illuminationsreimagined.particle.ChorusPetalParticle;
import io.github.illuminationsreimagined.particle.FireflyParticle;
import io.github.illuminationsreimagined.particle.ParticleKind;
import io.github.illuminationsreimagined.particle.ParticleTracker;
import io.github.illuminationsreimagined.particle.PoltergeistParticle;
import io.github.illuminationsreimagined.particle.PumpkinSpiritParticle;
import io.github.illuminationsreimagined.particle.Sprites;
import io.github.illuminationsreimagined.particle.WillOWispParticle;
import io.github.illuminationsreimagined.world.BiomeGroup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Stream;

/**
 * Dev-only in-game check for Minecraft 1.21.x, the same on every loader ({@code -PdevTest} on {@code runClient}): makes
 * a flat test world, builds the main game test's scene, checks every effect spawns naturally and the master switch
 * clears them, places effects in front of the camera for screenshots, opens the settings screen, and quits. Each check
 * logs {@code [devtest] OK:} or {@code [devtest] FAIL:}. Driven from a dev-only mixin; never in a release jar.
 */
public final class DevTest {
    public static final boolean ENABLED = Boolean.getBoolean("illuminations_reimagined.devTest");
    private static final String WORLD = "IR Dev Test";
    private static final int SETUP = 40;
    private static final int SAMPLE_END = SETUP + 400;
    private static final int SWITCH_OFF = SAMPLE_END + 10;
    private static final int SWITCH_CHECK = SWITCH_OFF + 3;
    private static final int PLACE = SWITCH_CHECK + 40;
    private static final int SHOTS = 4;
    private static final int CONFIG = PLACE + 3 + SHOTS * 15 + 5;
    private static final int QUIT = CONFIG + 25;

    private static boolean worldRequested;
    /** The loader's config-screen API found by {@link #loaderConfigScreen}, or null on Fabric. */
    private static String configHook;
    private static int ticksInWorld;
    private static BlockPos origin;
    private static final Map<ParticleKind, Integer> MAX_SEEN = new EnumMap<>(ParticleKind.class);
    private static int passed;
    private static int failed;

    private DevTest() {
    }

    /** Called at the end of every client tick. */
    public static void tick(Minecraft client) {
        if (client.level == null) {
            if (!worldRequested && client.screen instanceof TitleScreen) {
                worldRequested = true;
                client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
                createWorld(client);
            }
            return;
        }
        IntegratedServer server = client.getSingleplayerServer();
        if (client.player == null || server == null) {
            return;
        }
        ticksInWorld++;
        if (ticksInWorld == SETUP) {
            setUp(client, server);
        } else if (ticksInWorld > SETUP && ticksInWorld <= SAMPLE_END && ticksInWorld % 20 == 0) {
            for (ParticleKind kind : ParticleKind.values()) {
                MAX_SEEN.merge(kind, ParticleTracker.count(kind), Math::max);
            }
            if (ticksInWorld == SAMPLE_END) {
                checkNaturalSpawns();
            }
        } else if (ticksInWorld == SWITCH_OFF) {
            IlluminationsConfig.get().enabled = false;
        } else if (ticksInWorld == SWITCH_CHECK) {
            int total = 0;
            for (ParticleKind kind : ParticleKind.values()) {
                total += ParticleTracker.count(kind);
            }
            check(total == 0, "the master switch removes every live effect (" + total + " left)");
            IlluminationsConfig.get().enabled = true;
        } else if (ticksInWorld == PLACE) {
            placeForScreenshots(client, server);
        } else if (ticksInWorld > PLACE && ticksInWorld < CONFIG) {
            int since = ticksInWorld - PLACE - 3;
            if (since >= 0 && since % 15 == 0 && since / 15 < SHOTS) {
                IlluminationsReimagined.LOGGER.info("[devtest] shot {}: {}", since / 15, ParticleTracker.describe());
                grab(client, "effects_" + since / 15 + ".png");
            }
        } else if (ticksInWorld == CONFIG) {
            Screen screen = loaderConfigScreen(client);
            if (configHook != null) {
                check(screen instanceof IlluminationsConfigScreen, "the Mods list's Config button opens the settings screen ("
                        + configHook + ")");
            } else {
                IlluminationsReimagined.LOGGER.info("[devtest] no loader config hook here (Fabric: Mod Menu is not in dev runs)");
            }
            client.setScreen(screen != null ? screen : new IlluminationsConfigScreen(null));
        } else if (ticksInWorld == CONFIG + 10) {
            grab(client, "config_screen.png");
        } else if (ticksInWorld == QUIT) {
            IlluminationsReimagined.LOGGER.info("[devtest] RESULT: {} passed, {} failed", passed, failed);
            client.setScreen(null);
            client.stop();
        }
    }

    /**
     * The settings screen as the loader's Mods list opens it (its Config button), found by reflection because this test
     * is shared by every loader: Forge 47 (Forge and NeoForge 1.20.1) and Forge 52 use {@code ConfigScreenHandler},
     * NeoForge 21 uses {@code IConfigScreenFactory}. Null on Fabric, whose button belongs to Mod Menu (not in dev runs).
     */
    private static Screen loaderConfigScreen(Minecraft client) {
        try {
            Class<?> modList = Class.forName("net.minecraftforge.fml.ModList");
            configHook = "ConfigScreenHandler";
            Object container = ((Optional<?>) modList.getMethod("getModContainerById", String.class)
                    .invoke(modList.getMethod("get").invoke(null), IlluminationsReimagined.MOD_ID)).orElseThrow();
            Object info = Class.forName("net.minecraftforge.fml.ModContainer").getMethod("getModInfo").invoke(container);
            Optional<?> factory = (Optional<?>) Class.forName("net.minecraftforge.client.ConfigScreenHandler")
                    .getMethod("getScreenFactoryFor", Class.forName("net.minecraftforge.forgespi.language.IModInfo")).invoke(null, info);
            @SuppressWarnings("unchecked")
            Screen screen = factory.map(f -> ((BiFunction<Minecraft, Screen, Screen>) f).apply(client, null)).orElse(null);
            return screen;
        } catch (ClassNotFoundException e) {
            configHook = null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            IlluminationsReimagined.LOGGER.warn("[devtest] Forge config hook failed", e);
            return null;
        }
        try {
            Class<?> modList = Class.forName("net.neoforged.fml.ModList");
            configHook = "IConfigScreenFactory";
            Object container = ((Optional<?>) modList.getMethod("getModContainerById", String.class)
                    .invoke(modList.getMethod("get").invoke(null), IlluminationsReimagined.MOD_ID)).orElseThrow();
            Class<?> containerType = Class.forName("net.neoforged.fml.ModContainer");
            Object info = containerType.getMethod("getModInfo").invoke(container);
            Class<?> factoryType = Class.forName("net.neoforged.neoforge.client.gui.IConfigScreenFactory");
            Optional<?> factory = (Optional<?>) factoryType.getMethod("getForMod",
                    Class.forName("net.neoforged.neoforgespi.language.IModInfo")).invoke(null, info);
            if (factory.isEmpty()) {
                return null;
            }
            return (Screen) factoryType.getMethod("createScreen", containerType, Screen.class).invoke(factory.get(), container, null);
        } catch (ClassNotFoundException e) {
            configHook = null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            IlluminationsReimagined.LOGGER.warn("[devtest] NeoForge config hook failed", e);
        }
        return null;
    }

    private static void createWorld(Minecraft client) {
        try {
            Path dir = client.getLevelSource().getBaseDir().resolve(WORLD);
            if (Files.exists(dir)) {
                try (Stream<Path> files = Files.walk(dir)) {
                    files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
                }
            }
        } catch (IOException e) {
            IlluminationsReimagined.LOGGER.warn("[devtest] could not delete the old test world", e);
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        client.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261013L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    /** The main game test's scene and settings: every effect frequent, a dark room, pools, spirit sources. */
    private static void setUp(Minecraft client, IntegratedServer server) {
        IlluminationsConfig.resetToDefaults();
        IlluminationsConfig config = IlluminationsConfig.get();
        config.density = 1000;
        config.biomeGroup(BiomeGroup.PLAINS).plankton = SpawnRate.HIGH;
        config.biomeGroup(BiomeGroup.PLAINS).fireflies = SpawnRate.HIGH;
        config.biomeGroup(BiomeGroup.PLAINS).glowworms = SpawnRate.HIGH;
        config.eyesInTheDark.mode = SeasonalMode.ALWAYS;
        config.eyesInTheDark.rate = SpawnRate.HIGH;
        config.halloweenSpirits.mode = SeasonalMode.ALWAYS;
        BlockPos p = client.player.blockPosition();
        origin = p;
        int x = p.getX(), y = p.getY(), z = p.getZ();
        run(server, "time set midnight", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "weather clear",
                fill(x + 12, y - 1, z - 12, x + 30, y + 8, z + 12, "stone hollow"),
                String.format("setblock %d %d %d end_stone", x - 6, y - 1, z + 4),
                String.format("setblock %d %d %d chorus_flower", x - 6, y, z + 4),
                fill(x - 20, y - 1, z - 8, x - 8, y + 6, z + 8, "stone hollow"),
                fill(x - 19, y, z - 7, x - 9, y + 5, z + 7, "water"),
                fill(x - 8, y - 1, z - 30, x + 8, y + 5, z - 16, "stone hollow"),
                fill(x - 7, y, z - 29, x + 7, y + 4, z - 17, "water"),
                fill(x + 3, y, z - 7, x + 7, y, z - 3, "jack_o_lantern"),
                fill(x + 3, y, z + 3, x + 7, y, z + 7, "skeleton_skull"),
                String.format("setblock %d %d %d soul_lantern", x - 4, y, z - 6));
        for (int[] l : new int[][]{{-10, 2, 0}, {-12, 1, -4}, {-12, 1, 4}, {-15, 3, 0}, {-10, 1, -6}, {-10, 1, 6},
                {-14, 1, -6}, {-14, 1, 6}, {-18, 2, -3}, {-18, 2, 3}, {-16, 4, 0}, {-11, 4, 0}}) {
            run(server, String.format("setblock %d %d %d sea_lantern", x + l[0], y + l[1], z + l[2]));
        }
        run(server, String.format("tp @p %d %d %d 90 10", x, y, z));
    }

    private static void checkNaturalSpawns() {
        IlluminationsReimagined.LOGGER.info("[devtest] most seen over 400 night ticks: {}", MAX_SEEN);
        check(MAX_SEEN.get(ParticleKind.FIREFLY) > 0, "fireflies spawn at night in plains");
        check(MAX_SEEN.get(ParticleKind.GLOWWORM) > 0, "glowworms spawn under a ceiling");
        check(MAX_SEEN.get(ParticleKind.PLANKTON) > 0, "plankton spawns in dark water");
        check(MAX_SEEN.get(ParticleKind.CHORUS_PETAL) > 0, "chorus flower sheds petals");
        check(MAX_SEEN.get(ParticleKind.PRISMARINE_CRYSTAL) > 0, "sea lanterns spawn crystals");
        if (Sprites.isSkinAvailable(Sprites.PUMPKIN_SPIRIT_SKIN) && Sprites.isSkinAvailable(Sprites.POLTERGEIST_SKIN)) {
            check(MAX_SEEN.get(ParticleKind.PUMPKIN_SPIRIT) > 0, "jack o'lanterns release pumpkin spirits");
            check(MAX_SEEN.get(ParticleKind.POLTERGEIST) > 0, "skeleton skulls release poltergeists");
            check(MAX_SEEN.get(ParticleKind.WISP_EMBER) > 0, "spirits shed trail sparks");
        }
        IlluminationsReimagined.LOGGER.info("[devtest] eyes and lantern wisps are rare by design: eyes {}, wisps {}",
                MAX_SEEN.get(ParticleKind.EYES), MAX_SEEN.get(ParticleKind.WILL_O_WISP));
        for (ParticleKind kind : ParticleKind.values()) {
            int cap = kind.cap(IlluminationsConfig.get());
            check(MAX_SEEN.get(kind) <= cap, kind + " respects its cap (" + MAX_SEEN.get(kind) + " <= " + cap + ")");
        }
    }

    /** Spirits, fireflies and chorus petals in front of the camera at night, with the HUD hidden. */
    private static void placeForScreenshots(Minecraft client, IntegratedServer server) {
        BlockPos p = origin.above(2);
        run(server, "gamemode spectator @a", String.format("tp @a %d %d %d -90 -10", p.getX(), p.getY(), p.getZ()));
        client.options.hideGui = true;
        RandomSource r = client.level.getRandom();
        for (int i = 0; i < 3; i++) {
            ParticleTracker.spawn(new WillOWispParticle(client.level, p.getX() + 6 + i, p.getY() + 1, p.getZ() - 2 + i * 2));
        }
        ParticleTracker.spawn(new PumpkinSpiritParticle(client.level, p.getX() + 6, p.getY(), p.getZ() + 4));
        ParticleTracker.spawn(new PoltergeistParticle(client.level, p.getX() + 6, p.getY(), p.getZ() - 4));
        for (int i = 0; i < 20; i++) {
            ParticleTracker.spawn(FireflyParticle.create(client.level, p.getX() + 4 + r.nextDouble() * 6,
                    p.getY() - 2 + r.nextDouble() * 4, p.getZ() - 6 + r.nextDouble() * 12, 0xBFFF00));
            ParticleTracker.spawn(new ChorusPetalParticle(client.level, p.getX() + 5, p.getY() + 2, p.getZ(),
                    r.nextGaussian() * 0.05, r.nextGaussian() * 0.04 + 0.04, r.nextGaussian() * 0.05));
        }
    }

    private static void grab(Minecraft client, String name) {
        // Screenshot.grab saves into <dir>/screenshots.
        File dir = new File(System.getProperty("illuminations_reimagined.galleryDir", client.gameDirectory.getPath()), "devtest");
        dir.mkdirs();
        Screenshot.grab(dir, name, client.getMainRenderTarget(),
                message -> IlluminationsReimagined.LOGGER.info("[devtest] {}", message.getString()));
    }

    private static void check(boolean ok, String what) {
        if (ok) {
            passed++;
            IlluminationsReimagined.LOGGER.info("[devtest] OK: {}", what);
        } else {
            failed++;
            IlluminationsReimagined.LOGGER.error("[devtest] FAIL: {}", what);
        }
    }

    private static void run(IntegratedServer server, String... commands) {
        server.execute(() -> {
            for (String command : commands) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            }
        });
    }

    private static String fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        return String.format("fill %d %d %d %d %d %d %s", x1, y1, z1, x2, y2, z2, block);
    }
}
