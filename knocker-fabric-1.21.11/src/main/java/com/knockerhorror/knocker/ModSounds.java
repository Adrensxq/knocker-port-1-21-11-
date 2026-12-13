package com.knockerhorror.knocker;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Звуковые события регистрируются прямо из assets/knocker/sounds.json (его создаёт tools/convert_assets.py
 * из sound_definitions.json аддона). Поэтому имена событий те же, что в Bedrock:
 * "mob.scary_knocker.idle", "knocker.voice.3" и т.д.
 */
public final class ModSounds {
    private ModSounds() {}

    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();

    public static void register() {
        try (var in = ModSounds.class.getResourceAsStream("/assets/" + KnockerMod.MOD_ID + "/sounds.json")) {
            if (in == null) throw new IOException("sounds.json не найден");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String name : root.keySet()) {
                Identifier id = KnockerMod.id(name);
                SoundEvent ev = Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
                EVENTS.put(name, ev);
            }
        } catch (IOException e) {
            throw new RuntimeException("Не удалось зарегистрировать звуки Knocker", e);
        }
    }

    /** @return событие по имени из Bedrock (например "mob.scary_knocker.hit"), либо null */
    public static SoundEvent get(String name) {
        return EVENTS.get(name);
    }
}
