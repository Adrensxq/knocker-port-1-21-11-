package com.knockerhorror.knocker.command;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.logic.ChatHandler;
import com.knockerhorror.knocker.logic.Knockers;
import com.knockerhorror.knocker.logic.Summoning;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * /knocker bond | bond set <n> | bond add <n> | summon
 * (то же, что «.bond» в чате оригинала; права не ограничены — как и там).
 */
public final class KnockerCommand {
    private KnockerCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext ctx, Commands.CommandSelection sel) {
        d.register(Commands.literal("knocker")
                .then(Commands.literal("bond")
                        .executes(c -> { ChatHandler.showBond(c.getSource().getPlayerOrException(), "Связь: "); return 1; })
                        .then(Commands.literal("set").then(Commands.argument("value", IntegerArgumentType.integer(0, 500))
                                .executes(c -> {
                                    ServerPlayer p = c.getSource().getPlayerOrException();
                                    BondStore.set(p.getUUID(), IntegerArgumentType.getInteger(c, "value"));
                                    ChatHandler.showBond(p, "Связь установлена: ");
                                    return 1;
                                })))
                        .then(Commands.literal("add").then(Commands.argument("value", IntegerArgumentType.integer(-500, 500))
                                .executes(c -> {
                                    ServerPlayer p = c.getSource().getPlayerOrException();
                                    BondStore.add(p.getUUID(), IntegerArgumentType.getInteger(c, "value"));
                                    ChatHandler.showBond(p, "Связь установлена: ");
                                    return 1;
                                }))))
                .then(Commands.literal("summon").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Knockers.any(c.getSource().getServer()) != null) {
                        c.getSource().sendFailure(Component.literal("Кнокер уже есть в мире (используйте «где ты» в чате)."));
                        return 0;
                    }
                    Vec3 spot = Summoning.findSafeSpotNear(p, 3, 6);
                    Summoning.spawnAt(Knockers.levelOf(p), spot != null ? spot : p.position(), p);
                    return 1;
                })));
    }
}
