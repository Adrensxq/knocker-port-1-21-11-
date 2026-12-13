package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.ModEntities;
import com.knockerhorror.knocker.entity.KnockerEntity;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Появление / вызов Кнокера (findSafeSpotNear, findMe, help из main.js). */
public final class Summoning {
    private Summoning() {}

    public static boolean isFreeSpot(ServerLevel level, int x, int y, int z) {
        BlockState ground = level.getBlockState(new BlockPos(x, y - 1, z));
        BlockState feet = level.getBlockState(new BlockPos(x, y, z));
        BlockState head = level.getBlockState(new BlockPos(x, y + 1, z));
        return !ground.isAir() && ground.getFluidState().isEmpty() && feet.isAir() && head.isAir();
    }

    /** Свободная клетка на расстоянии minD..maxD от игрока, или null. */
    public static Vec3 findSafeSpotNear(ServerPlayer player, int minD, int maxD) {
        ServerLevel level = Knockers.levelOf(player);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int d = minD; d <= maxD; d++) {
            double start = rnd.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 12; i++) {
                double a = start + (i / 12.0) * Math.PI * 2;
                int bx = (int) Math.floor(player.getX() + Math.cos(a) * d);
                int bz = (int) Math.floor(player.getZ() + Math.sin(a) * d);
                for (int dy = 3; dy >= -4; dy--) {
                    int by = (int) Math.floor(player.getY()) + dy;
                    if (isFreeSpot(level, bx, by, bz)) return new Vec3(bx + 0.5, by, bz + 0.5);
                }
            }
        }
        return null;
    }

    public static KnockerEntity spawnAt(ServerLevel level, Vec3 pos, ServerPlayer faceTo) {
        KnockerEntity k = ModEntities.KNOCKER.spawn(level, BlockPos.containing(pos), EntitySpawnReason.COMMAND);
        if (k != null && faceTo != null) {
            float yaw = (float) (Math.atan2(-(faceTo.getX() - pos.x), faceTo.getZ() - pos.z) * 180 / Math.PI);
            k.setYRot(yaw);
            k.setYHeadRot(yaw);
        }
        return k;
    }

    /** «Найди меня» / «Помоги»: если Кнокера нет — появляется рядом, если далеко — переносится, если близко — идёт сам. */
    public static void bring(ServerPlayer player, boolean help) {
        var server = player.level().getServer();
        if (server == null) return;
        ServerLevel level = Knockers.levelOf(player);
        Vec3 safe = findSafeSpotNear(player, help ? 2 : 3, 6);
        if (safe == null) safe = player.position();

        KnockerEntity k = Knockers.any(server);
        if (k == null) {
            k = spawnAt(level, safe, player);
        } else {
            k.stopLying();
            boolean far = k.level() != player.level() || k.distanceTo(player) > 40 || Math.abs(k.getY() - player.getY()) > 6;
            if (far) {
                k.teleportTo(level, safe.x, safe.y, safe.z, java.util.Set.of(), k.getYRot(), k.getXRot(), true);
            } else if (!k.isSitting()) {
                Vec3 look = player.getLookAngle();
                double len = Math.hypot(look.x, look.z);
                if (len < 0.01) len = 1;
                k.getNavigation().moveTo(player.getX() + look.x / len * 2, player.getY(), player.getZ() + look.z / len * 2, 1.0);
            }
        }
        if (help && k != null) k.startGuardian(400);
    }
}
