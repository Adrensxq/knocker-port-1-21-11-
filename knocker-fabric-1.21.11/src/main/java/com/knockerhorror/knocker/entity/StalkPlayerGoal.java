package com.knockerhorror.knocker.entity;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.logic.Orders;
import com.knockerhorror.knocker.logic.Summoning;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * «Преследование» при привязанности >= 400 (порт цикла из main.js, строки ~1747-1826).
 * Он не ходит рядом как ручной волк: подходит, если ты дальше 14 блоков, замирает на 9,
 * стоит неподвижно, пока ты смотришь прямо на него, и появляется у тебя за спиной, если очень далеко.
 */
public class StalkPlayerGoal extends Goal {
    private static final int FOLLOW_MIN_BOND = 400;
    private static final double FAR = 14, NEAR = 9, TELEPORT = 160;

    private final KnockerEntity k;
    private ServerPlayer target;
    private boolean moving;
    private int reappearCooldown;

    public StalkPlayerGoal(KnockerEntity k) {
        this.k = k;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private ServerPlayer pickTarget() {
        if (!(k.level() instanceof ServerLevel level) || level.getServer() == null) return null;
        ServerPlayer best = null, otherDim = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (BondStore.hasFlag(p.getUUID(), Orders.FLAG_NOFOLLOW) || BondStore.get(p.getUUID()) < FOLLOW_MIN_BOND) continue;
            if (p.level() != k.level()) { if (otherDim == null) otherDim = p; continue; }
            double d = Math.hypot(p.getX() - k.getX(), p.getZ() - k.getZ());
            if (d < bestD) { bestD = d; best = p; }
        }
        return best != null ? best : otherDim;
    }

    @Override
    public boolean canUse() {
        if (k.isSitting() || k.isBusy()) { k.setCompanion(false); return false; }
        target = pickTarget();
        k.setCompanion(target != null);
        return target != null;
    }

    @Override
    public boolean canContinueToUse() { return canUse(); }

    @Override
    public void stop() { k.getNavigation().stop(); }

    private boolean playerSees(ServerPlayer p) {
        Vec3 v = p.getLookAngle();
        double dx = k.getX() - p.getX(), dz = k.getZ() - p.getZ();
        double len = Math.hypot(dx, dz);
        double hl = Math.hypot(v.x, v.z);
        if (len < 1e-6 || hl < 1e-6) return false;
        return (dx * v.x + dz * v.z) / (len * hl) > 0.75;
    }

    private void reappearBehind(ServerPlayer p) {
        Vec3 v = p.getLookAngle();
        double hl = Math.hypot(v.x, v.z);
        if (hl < 1e-6) hl = 1;
        ServerLevel level = (ServerLevel) p.level();
        for (int d : new int[]{18, 14, 10}) {
            double x = p.getX() - v.x / hl * d, z = p.getZ() - v.z / hl * d;
            int bx = (int) Math.floor(x), by = (int) Math.floor(p.getY()), bz = (int) Math.floor(z);
            if (Summoning.isFreeSpot(level, bx, by, bz)) {
                k.teleportTo(level, x, p.getY(), z, java.util.Set.of(), k.getYRot(), k.getXRot(), true);
                return;
            }
        }
    }

    @Override
    public void tick() {
        if (target == null) return;
        if (reappearCooldown > 0) reappearCooldown--;
        double dist = Math.hypot(target.getX() - k.getX(), target.getZ() - k.getZ());

        if (target.level() != k.level() || dist > TELEPORT) {
            if (reappearCooldown == 0) { reappearBehind(target); reappearCooldown = 40; }
            return;
        }
        if (dist > FAR) moving = true; else if (dist < NEAR) moving = false;
        if (!moving) { k.getNavigation().stop(); return; }

        // пока игрок смотрит на него в упор — стоит; плюс случайные паузы
        if (dist < 40 && playerSees(target)) { k.getNavigation().stop(); return; }
        if (k.tickCount % 4 != 0) return;
        if (k.getRandom().nextFloat() < 0.25f) return;

        k.getNavigation().moveTo(target, dist > 28 ? 1.4 : 0.8);
        k.getLookControl().setLookAt(target, 30f, 30f);
    }
}
