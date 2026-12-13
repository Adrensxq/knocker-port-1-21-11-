package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.KnockerMod;
import com.knockerhorror.knocker.ModSounds;
import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import com.knockerhorror.knocker.dialogue.Dialogue;
import com.knockerhorror.knocker.entity.KnockerEntity;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Речь Кнокера: сообщение в чат + «голос» (порт say / talkVoice / sendAmbient из main.js). */
public final class Speech {
    private Speech() {}

    public static final String PREFIX = "§8[ Кнокер ]  ";
    private static final int CHATTER_GAP = 6000;   // 5 минут между «самопроизвольными» репликами

    private static final Map<UUID, Long> lastChatter = new HashMap<>();
    private static final Map<UUID, Long> voiceBusy = new HashMap<>();

    public static void broadcast(String text) {
        MinecraftServer s = KnockerMod.server;
        if (s != null) s.getPlayerList().broadcastSystemMessage(Component.literal(text), false);
    }

    /** Реплика видна всем игрокам (как world.sendMessage в оригинале). */
    public static void say(ServerPlayer player, String message, int tier, int delayTicks) {
        UUID id = player.getUUID();
        String line = message.replace("{name}", Knockers.name(player));
        Runnable send = () -> {
            broadcast(PREFIX + Tier.color(tier) + line);
            ServerPlayer p = playerOf(id);
            if (p != null) talkVoice(p, line);
        };
        if (delayTicks <= 0) send.run(); else Scheduler.runLater(delayTicks, send);
    }

    public static void sayDelayed(ServerPlayer player, String l1, String l2, int tier, int pause) {
        say(player, l1, tier, 0);
        say(player, l2, tier, pause);
    }

    /** Одна реплика из пула (строка или пара строк) без изменения привязанности. */
    public static void speak(ServerPlayer player, String[] entry, int tier) {
        if (entry.length >= 2) sayDelayed(player, entry[0], entry[1], tier, 45);
        else say(player, entry[0], tier, 0);
    }

    /** respond() из оригинала: реплика из пула по уровню + прирост привязанности. */
    public static void respond(ServerPlayer player, List<List<String[]>> pool, int tier, int gain) {
        if (pool == null) return;
        speak(player, Dialogue.pick(pool, tier), tier);
        if (gain > 0) BondStore.add(player.getUUID(), gain);
    }

    /** Личное сообщение без голоса (подсказки, ошибки). */
    public static void whisper(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(PREFIX + text));
    }

    public static boolean chatterOk(ServerPlayer player, int gap) {
        long now = Scheduler.now();
        long last = lastChatter.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
        if (now - last < gap) return false;
        lastChatter.put(player.getUUID(), now);
        return true;
    }

    public static boolean chatterOk(ServerPlayer player) { return chatterOk(player, CHATTER_GAP); }

    /** Реплика «сама по себе»: иногда в actionbar, иногда в чат. */
    public static void ambient(ServerPlayer player, String line, int tier) {
        String color = Tier.color(tier);
        String text = line.replace("{name}", Knockers.name(player));
        if (ThreadLocalRandom.current().nextDouble() < 0.35 && text.length() <= 42) {
            player.displayClientMessage(Component.literal(color + text), true);
        } else {
            player.sendSystemMessage(Component.literal(PREFIX + color + text));
        }
        talkVoice(player, text);
    }

    // ───────────────────────────── голос ─────────────────────────────

    private static ServerPlayer playerOf(UUID id) {
        MinecraftServer s = KnockerMod.server;
        return s == null ? null : s.getPlayerList().getPlayer(id);
    }

    private static void playVoice(UUID playerId, String soundName, float volume, float pitch) {
        ServerPlayer p = playerOf(playerId);
        SoundEvent ev = ModSounds.get(soundName);
        if (p == null || ev == null) return;
        KnockerEntity k = Knockers.nearest(p, 32);
        if (k != null) {
            Knockers.levelOf(p).playSound(null, k.getX(), k.getY() + 1.6, k.getZ(), ev, SoundSource.NEUTRAL, volume, pitch);
        } else {
            p.playNotifySound(ev, SoundSource.NEUTRAL, Math.min(volume, 0.8f), pitch);
        }
    }

    /**
     * Озвучка: три фразы с готовыми записями проигрываются целиком, остальное «бормочется» — на каждое слово
     * случайный короткий звук knocker.voice.N с паузами, зависящими от длины звука и знаков препинания.
     */
    public static void talkVoice(ServerPlayer player, String text) {
        UUID id = player.getUUID();
        long now = Scheduler.now();
        long busy = voiceBusy.getOrDefault(id, 0L);

        String key = text.replaceAll("§.", "").trim().toLowerCase(Locale.ROOT);
        Dialogue.VoiceLine rec = Dialogue.voiceLine(key);
        if (rec != null) {
            long at = Math.max(1, busy - now + 2);
            voiceBusy.put(id, now + at + rec.ticks());
            Scheduler.runLater((int) at, () -> playVoice(id, rec.sound(), 1f, 1f));
            return;
        }

        String clean = text.replaceAll("§.", "").replaceAll("\\*[^*]*\\*", " ");
        List<String> words = Arrays.stream(clean.split("\\s+"))
                .filter(w -> w.matches("(?s).*[\\p{L}\\p{N}].*")).limit(18).toList();
        int[] ms = Dialogue.voiceMs();
        if (words.isEmpty() || ms.length == 0) return;

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double t = Math.max(1, busy - now + 2) * 50.0;   // мс от сейчас
        int last = -1;
        for (String w : words) {
            int i;
            do { i = rnd.nextInt(ms.length); } while (i == last && ms.length > 1);
            last = i;
            int at = (int) Math.round(t / 50.0);
            final int idx = i;
            final float pitch = 0.97f + rnd.nextFloat() * 0.06f;
            Scheduler.runLater(Math.max(1, at), () -> playVoice(id, "knocker.voice." + idx, 1f, pitch));
            t += ms[i] + 40 + rnd.nextDouble() * 50
                    + (w.matches("(?s).*[.!?…]$") ? 220 : w.matches("(?s).*[,;:—-]$") ? 110 : 0);
        }
        voiceBusy.put(id, now + (long) Math.ceil(t / 50.0));
    }
}
