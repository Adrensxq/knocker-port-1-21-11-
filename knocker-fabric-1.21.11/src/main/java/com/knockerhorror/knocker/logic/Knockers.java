package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.KnockerMod;
import com.knockerhorror.knocker.entity.KnockerEntity;
import com.knockerhorror.knocker.entity.SharfikEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;

/** Поиск Кнокеров/Шарфиков (аналог nearestKnocker / allKnockers из main.js). */
public final class Knockers {
    private Knockers() {}

    public static ServerLevel levelOf(ServerPlayer p) {
        return (ServerLevel) p.level();
    }

    public static KnockerEntity nearest(ServerPlayer p, double maxDist) {
        List<KnockerEntity> list = levelOf(p).getEntitiesOfClass(KnockerEntity.class,
                p.getBoundingBox().inflate(maxDist), k -> k.distanceTo(p) <= maxDist);
        return list.stream().min(Comparator.comparingDouble(k -> k.distanceTo(p))).orElse(null);
    }

    public static List<KnockerEntity> all(MinecraftServer server) {
        List<KnockerEntity> out = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            out.addAll(level.getEntities(EntityTypeTest.forClass(KnockerEntity.class), k -> true));
        }
        return out;
    }

    public static List<SharfikEntity> allSharfiks(MinecraftServer server) {
        List<SharfikEntity> out = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            out.addAll(level.getEntities(EntityTypeTest.forClass(SharfikEntity.class), s -> true));
        }
        return out;
    }

    public static KnockerEntity any(MinecraftServer server) {
        List<KnockerEntity> l = all(server);
        return l.isEmpty() ? null : l.get(0);
    }

    public static String name(ServerPlayer p) {
        return p.getName().getString();
    }
}
