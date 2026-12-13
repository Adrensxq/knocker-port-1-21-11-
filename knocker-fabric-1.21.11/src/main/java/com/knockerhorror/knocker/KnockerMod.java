package com.knockerhorror.knocker;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.command.KnockerCommand;
import com.knockerhorror.knocker.dialogue.Dialogue;
import com.knockerhorror.knocker.logic.ChatHandler;
import com.knockerhorror.knocker.logic.KnockerDirector;
import com.knockerhorror.knocker.logic.Scheduler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Порт аддона «Пошлый Кнокер» (Bedrock Script API) на Fabric 1.21.11.
 * Оригинальный скрипт: KNOCKERbeh2/scripts/main.js.
 */
public class KnockerMod implements ModInitializer {
    public static final String MOD_ID = "knocker";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Текущий сервер (одиночная игра = встроенный сервер). Нужен коду, у которого нет под рукой Level. */
    public static volatile MinecraftServer server;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        // Порядок важен: звуки -> сущности (звуки используются в сущности) -> предметы
        ModSounds.register();
        ModEntities.register();
        ModItems.register();
        Dialogue.load();

        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            BondStore.load(s);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            BondStore.save();
            Scheduler.clear();
            server = null;
        });

        ServerTickEvents.END_SERVER_TICK.register(KnockerDirector::tick);

        // Реплики игрока в чате (порт dispatchChat) и команда «.bond»
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register(ChatHandler::allowChat);
        ServerMessageEvents.CHAT_MESSAGE.register(ChatHandler::onChat);

        // Первое появление в мире + выдача «Шёпота»
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> KnockerDirector.onJoin(handler.getPlayer()));

        CommandRegistrationCallback.EVENT.register(KnockerCommand::register);

        LOGGER.info("Knocker: порт загружен (этап 1 — см. README, что ещё не перенесено)");
    }
}
