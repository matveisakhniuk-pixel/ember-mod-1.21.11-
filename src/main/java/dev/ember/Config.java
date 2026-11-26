package dev.ember;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** All settings live here. Saved to config/ember.json. Mode: 0 = Rainbow, 1 = Static. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ember.json");
    private static Config instance = new Config();

    public boolean glow = true;

    // HUD
    public boolean info = true;
    public boolean keys = true;
    public boolean armor = true;
    public boolean effects = true;

    // Crosshair
    public boolean crosshair = true;
    public int chSize = 7, chGap = 3, chWidth = 2, chColor = 0;

    // Zoom
    public boolean zoom = true;
    public int zoomFov = 30;

    // China hat
    public boolean hat = true;
    public int hatMode = 0, hatColor = 0, hatSize = 100;

    // Trail
    public boolean trail = true;
    public int trailMode = 0, trailColor = 0, trailLength = 60, trailWidth = 3;

    // Jump circles
    public boolean jump = true;
    public int jumpMode = 0, jumpColor = 0, jumpRadius = 3, jumpDur = 800;

    private Config() {}

    public static Config get() {
        return instance;
    }

    public static int pal(int idx) {
        return Theme.PALETTE[Math.floorMod(idx, Theme.PALETTE.length)];
    }

    public static void load() {
        try (Reader r = Files.newBufferedReader(FILE)) {
            Config c = GSON.fromJson(r, Config.class);
            if (c != null) instance = c;
        } catch (Exception ignored) {
            // first launch: keep defaults
        }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(FILE)) {
            GSON.toJson(instance, w);
        } catch (Exception ignored) {
        }
    }
}
