package dev.tntclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.tntclient.modules.Visuals;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** GSON persistence: .minecraft/config/tntclient/default.json (+ named profiles). */
public final class ConfigManager {
    private ConfigManager() {}

    public static class ModData { public boolean enabled; public int key = -1; public float x, y; }

    public static class Data {
        public String accent = "#FF3B3B";
        public String profile = "SMP";
        public Map<String, ModData> modules = new LinkedHashMap<>();
        public Map<String, Integer> kit = defaultKit();
        public List<Visuals.WaypointsDeathBeam.Wp> waypoints = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("tntclient");
    public static Data data = new Data();
    private static boolean dirty;
    private static int counter;

    public static Map<String, Integer> defaultKit() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("minecraft:tnt", 64); m.put("minecraft:flint_and_steel", 2); m.put("minecraft:obsidian", 64);
        m.put("minecraft:ender_pearl", 16); m.put("minecraft:golden_apple", 16);
        m.put("minecraft:totem_of_undying", 3); m.put("minecraft:water_bucket", 1); m.put("minecraft:shield", 1);
        return m;
    }

    public static void dirty() { dirty = true; }

    public static void tick() {
        if (dirty && ++counter % 100 == 0) save();
    }

    private static Path file(String name) { return DIR.resolve(name.toLowerCase(Locale.ROOT) + ".json"); }

    public static void load() {
        try {
            Files.createDirectories(DIR);
            Path f = file("default");
            if (Files.exists(f)) {
                Data d = GSON.fromJson(Files.readString(f), Data.class);
                if (d != null) apply(d);
            } else save();
        } catch (Exception e) {
            TNTClient.LOG.error("Failed to load TNT Client config", e);
        }
    }

    private static void apply(Data d) {
        if (d.modules == null) d.modules = new LinkedHashMap<>();
        if (d.kit == null || d.kit.isEmpty()) d.kit = defaultKit();
        if (d.waypoints == null) d.waypoints = new ArrayList<>();
        if (d.profile == null) d.profile = "SMP";
        data = d;
        Theme.setAccent(d.accent == null ? "#FF3B3B" : d.accent);
        for (Module m : ModuleManager.modules) {
            ModData md = d.modules.get(m.name);
            if (md == null) continue;
            m.key = md.key;
            if (m.hasHud) { m.hudX = md.x; m.hudY = md.y; }
            m.setEnabled(md.enabled);
        }
    }

    private static Data snapshot() {
        for (Module m : ModuleManager.modules) {
            ModData md = new ModData();
            md.enabled = m.enabled; md.key = m.key; md.x = m.hudX; md.y = m.hudY;
            data.modules.put(m.name, md);
        }
        data.accent = Theme.hex();
        return data;
    }

    private static void write(Path f, Data d) throws IOException {
        Files.createDirectories(DIR);
        Files.writeString(f, GSON.toJson(d));
    }

    public static void save() {
        try { write(file("default"), snapshot()); dirty = false; }
        catch (IOException e) { TNTClient.LOG.error("Failed to save TNT Client config", e); }
    }

    public static void saveProfile(String name) {
        try { write(file(name), snapshot()); }
        catch (IOException e) { TNTClient.LOG.error("Failed to save profile " + name, e); }
    }

    /** Loads a named preset; waypoints and kit stay global. Returns false if the preset was created fresh. */
    public static boolean loadProfile(String name) {
        Path f = file(name);
        if (!Files.exists(f)) { data.profile = name; saveProfile(name); save(); return false; }
        try {
            Data d = GSON.fromJson(Files.readString(f), Data.class);
            if (d == null) return false;
            d.waypoints = data.waypoints;
            d.kit = data.kit;
            apply(d);
            data.profile = name;
            save();
            return true;
        } catch (Exception e) {
            TNTClient.LOG.error("Failed to load profile " + name, e);
            return false;
        }
    }
}
