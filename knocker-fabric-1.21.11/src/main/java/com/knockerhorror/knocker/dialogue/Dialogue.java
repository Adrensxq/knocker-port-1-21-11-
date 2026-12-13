package com.knockerhorror.knocker.dialogue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.knockerhorror.knocker.KnockerMod;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Реплики Кнокера. Все таблицы лежат в data/knocker/dialogue.json (их автоматически вытаскивает
 * tools/convert_assets.py из main.js), так что тексты можно править, не трогая Java.
 *
 * Структура «пула»: [уровень привязанности 0..3] -> список реплик; реплика = одна строка или пара строк
 * (вторая произносится с паузой).
 */
public final class Dialogue {
    private Dialogue() {}

    public record VoiceLine(String sound, int ticks) {}

    private static JsonObject root;
    private static ChatMatcher matcher;
    private static int[] voiceMs;
    private static final Map<String, VoiceLine> VOICE_LINES = new HashMap<>();
    private static final Map<String, Integer> GAIN = new HashMap<>();

    public static void load() {
        try (var in = Dialogue.class.getResourceAsStream("/data/" + KnockerMod.MOD_ID + "/dialogue.json")) {
            if (in == null) throw new IOException("dialogue.json не найден");
            root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new RuntimeException("Не удалось загрузить диалоги Knocker", e);
        }

        List<ChatMatcher.Trigger> triggers = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("CHAT_TRIGGERS")) {
            JsonObject o = el.getAsJsonObject();
            triggers.add(new ChatMatcher.Trigger(
                    Pattern.compile(o.get("regex").getAsString()),
                    o.get("action").getAsString(),
                    o.get("anywhere").getAsBoolean()));
        }
        matcher = new ChatMatcher(triggers);

        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("GAIN").entrySet()) {
            GAIN.put(e.getKey(), e.getValue().getAsInt());
        }

        JsonArray ms = root.getAsJsonArray("VOICE_MS");
        voiceMs = new int[ms.size()];
        for (int i = 0; i < voiceMs.length; i++) voiceMs[i] = ms.get(i).getAsInt();

        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("VOICE_LINES").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            VOICE_LINES.put(e.getKey(), new VoiceLine(o.get("snd").getAsString(), o.get("ticks").getAsInt()));
        }
        KnockerMod.LOGGER.info("Knocker: загружено {} триггеров чата, {} категорий диалогов",
                triggers.size(), root.getAsJsonObject("R").size());
    }

    public static ChatMatcher matcher() { return matcher; }
    public static int[] voiceMs() { return voiceMs; }
    public static VoiceLine voiceLine(String cleanLowerText) { return VOICE_LINES.get(cleanLowerText); }

    /** Прирост привязанности за категорию реплики (таблица gain из handleCategory). */
    public static int gain(String category) { return GAIN.getOrDefault(category, 1); }

    /** Пул из раздела (R, AMBIENT, AMBIENT_EXTRA, AMBIENT_MORE, POSS) по ключу; null, если нет. */
    public static List<List<String[]>> pool(String section, String key) {
        JsonObject sec = root.getAsJsonObject(section);
        if (sec == null || !sec.has(key)) return null;
        return parsePool(sec.get(key).getAsJsonArray());
    }

    /** Пул верхнего уровня (CHAT_FALLBACK, BREAD_LINES, ...). */
    public static List<List<String[]>> topPool(String key) {
        if (!root.has(key)) return null;
        return parsePool(root.get(key).getAsJsonArray());
    }

    // Разбор делаем при каждом обращении — таблицы маленькие, а так нет лишнего изменяемого состояния.
    private static List<List<String[]>> parsePool(JsonArray tiers) {
        List<List<String[]>> out = new ArrayList<>(tiers.size());
        for (JsonElement t : tiers) {
            List<String[]> entries = new ArrayList<>();
            for (JsonElement e : t.getAsJsonArray()) {
                if (e.isJsonArray()) {
                    JsonArray pair = e.getAsJsonArray();
                    String[] lines = new String[pair.size()];
                    for (int i = 0; i < lines.length; i++) lines[i] = pair.get(i).getAsString();
                    entries.add(lines);
                } else {
                    entries.add(new String[]{e.getAsString()});
                }
            }
            out.add(entries);
        }
        return out;
    }

    public static <T> T pick(List<T> list) {
        return list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    public static String[] pick(List<List<String[]>> pool, int tier) {
        List<String[]> entries = pool.get(Math.max(0, Math.min(pool.size() - 1, tier)));
        return pick(entries);
    }
}
