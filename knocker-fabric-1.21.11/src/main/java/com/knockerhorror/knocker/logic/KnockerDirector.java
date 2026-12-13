package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.ModItems;
import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import com.knockerhorror.knocker.dialogue.Dialogue;
import com.knockerhorror.knocker.entity.KnockerEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Всё, что в оригинале крутилось в system.runInterval: «самопроизвольные» реплики, Шёпот, первое появление. */
public final class KnockerDirector {
    private KnockerDirector() {}

    private static final Map<UUID, Long> ambientNext = new HashMap<>();

    public static void tick(MinecraftServer server) {
        Scheduler.tick();
        long t = Scheduler.now();
        if (t % 100 == 0) ambientTick(server, t);
        if (t % 200 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) giveWhisper(p);
        if (t % 1200 == 0) BondStore.saveIfDirty();
    }

    // ───────────────────────── первое появление ─────────────────────────

    public static void onJoin(ServerPlayer player) {
        Scheduler.runLater(5, () -> giveWhisper(player));
        Scheduler.runLater(20, () -> giveWhisper(player));
        Scheduler.runLater(100, () -> {
            var server = player.level().getServer();
            if (server == null || BondStore.firstSpawned()) return;
            if (!Knockers.all(server).isEmpty()) { BondStore.markFirstSpawned(); return; }
            Vec3 spot = Summoning.findSafeSpotNear(player, 5, 9);
            if (spot == null) return;
            Summoning.spawnAt(Knockers.levelOf(player), spot, player);
            BondStore.markFirstSpawned();
            Scheduler.runLater(60, () -> Speech.say(player, "Привет. Я давно тебя ждал.", 0, 0));
        });
    }

    // ───────────────────────── «Шёпот» ─────────────────────────

    /** Как в оригинале: если предмета нет в инвентаре, он выдаётся снова. */
    public static void giveWhisper(ServerPlayer p) {
        if (p.isRemoved() || ModItems.WHISPER == null) return;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ModItems.WHISPER)) return;
        }
        inv.add(new ItemStack(ModItems.WHISPER));
    }

    // ───────────────────────── фоновые реплики ─────────────────────────

    private static void ambientTick(MinecraftServer server, long now) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                Long nxt = ambientNext.get(p.getUUID());
                if (nxt == null) { ambientNext.put(p.getUUID(), now + 600 + rnd.nextInt(1200)); continue; }
                if (now < nxt) continue;

                KnockerEntity k = Knockers.nearest(p, 40);
                if (k == null) continue;

                int tier = Tier.of(BondStore.get(p.getUUID()));
                double dist = Math.hypot(k.getX() - p.getX(), k.getZ() - p.getZ());
                ServerLevel level = Knockers.levelOf(p);

                String kind = "general";
                double r = rnd.nextDouble();
                if (k.isSitting()) kind = "sitting";
                else if (k.isInvisible()) kind = r < 0.6 ? "invisible" : "general";
                else if (dist < 4) kind = r < 0.6 ? "near" : "general";
                else if (dist > 16) kind = r < 0.6 ? "far" : "general";
                else if (k.isCompanion() && r < 0.4) kind = "following";
                else if (r < 0.3 && level.isRaining()) kind = "rain";
                else if (r < 0.35 && level.dimension() == Level.OVERWORLD && p.getY() < 40) kind = "underground";
                else if (r < 0.45) kind = "quirks";
                else if (r < 0.7) kind = KnockerEntity.isNight(level) ? "night" : "day";

                ambientNext.put(p.getUUID(), now + 6000 + rnd.nextInt(4800));   // раз в 5–9 минут
                if (!Speech.chatterOk(p)) continue;

                double rr = rnd.nextDouble();
                List<List<String[]>> more = Dialogue.pool("AMBIENT_MORE", kind);
                List<List<String[]>> extra = Dialogue.pool("AMBIENT_EXTRA", kind);
                List<List<String[]>> base = Dialogue.pool("AMBIENT", kind);
                List<List<String[]>> chosen;
                if (rr < 0.5 && more != null && !more.get(tier).isEmpty()) chosen = more;
                else if (rr < 0.8 && extra != null) chosen = extra;
                else if (base != null) chosen = base;
                else chosen = more;
                if (chosen != null && !chosen.get(tier).isEmpty()) {
                    Speech.ambient(p, Dialogue.pick(chosen, tier)[0], tier);
                }
            } catch (RuntimeException ignored) {
                // один игрок не должен ломать цикл для остальных
            }
        }
    }
}
