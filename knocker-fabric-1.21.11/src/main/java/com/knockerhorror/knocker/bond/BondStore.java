package com.knockerhorror.knocker.bond;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.knockerhorror.knocker.KnockerMod;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Хранилище привязанности (bond, 0..500) и «тегов-флагов» игрока.
 * В Bedrock это был scoreboard-objective "bond" + теги игрока (k_said_goaway, k_nofollow, ...).
 * Здесь — простой JSON-файл в папке мира: world/knocker_data.json. Не зависит от версии Minecraft.
 */
public final class BondStore {
    private BondStore() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class PlayerData {
        int bond = 0;
        Set<String> flags = new HashSet<>();
    }

    private static final class Data {
        Map<String, PlayerData> players = new HashMap<>();
        /** аналог dynamic property "k_first_spawned": первое появление уже было в этом мире */
        boolean firstSpawned = false;
    }

    private static Data data = new Data();
    private static Path file;
    private static boolean dirty = false;

    public static synchronized void load(MinecraftServer server) {
        file = server.getWorldPath(LevelResource.ROOT).resolve("knocker_data.json");
        data = new Data();
        dirty = false;
        if (Files.exists(file)) {
            try {
                Data d = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                if (d != null && d.players != null) data = d;
            } catch (IOException | RuntimeException e) {
                KnockerMod.LOGGER.error("Не удалось прочитать {} — начинаем с чистого листа", file, e);
            }
        }
    }

    public static synchronized void save() {
        if (file == null) return;
        try {
            Files.writeString(file, GSON.toJson(data), StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException e) {
            KnockerMod.LOGGER.error("Не удалось сохранить {}", file, e);
        }
    }

    public static synchronized void saveIfDirty() {
        if (dirty) save();
    }

    private static PlayerData pd(UUID id) {
        return data.players.computeIfAbsent(id.toString(), k -> new PlayerData());
    }

    public static synchronized int get(UUID id) {
        PlayerData p = data.players.get(id.toString());
        return p == null ? 0 : p.bond;
    }

    public static synchronized void set(UUID id, int value) {
        pd(id).bond = Math.max(0, Math.min(Tier.MAX_BOND, value));
        dirty = true;
    }

    public static synchronized void add(UUID id, int amount) {
        set(id, get(id) + amount);
    }

    public static synchronized boolean hasFlag(UUID id, String flag) {
        PlayerData p = data.players.get(id.toString());
        return p != null && p.flags.contains(flag);
    }

    public static synchronized void addFlag(UUID id, String flag) {
        if (pd(id).flags.add(flag)) dirty = true;
    }

    public static synchronized void removeFlag(UUID id, String flag) {
        PlayerData p = data.players.get(id.toString());
        if (p != null && p.flags.remove(flag)) dirty = true;
    }

    public static synchronized boolean firstSpawned() { return data.firstSpawned; }

    public static synchronized void markFirstSpawned() {
        data.firstSpawned = true;
        dirty = true;
    }
}
