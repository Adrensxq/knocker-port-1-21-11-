package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import com.knockerhorror.knocker.dialogue.Dialogue;
import com.knockerhorror.knocker.entity.KnockerEntity;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerPlayer;

/** Приказы «сядь / встань / ходи за мной» (handleOrder, chatFollow). */
public final class Orders {
    private Orders() {}

    private static final double[] SIT_CHANCE = {0, 0.10, 0.30, 0.55};
    public static final String FLAG_NOFOLLOW = "k_nofollow";

    public static void follow(ServerPlayer p, boolean wantOn) {
        boolean off = BondStore.hasFlag(p.getUUID(), FLAG_NOFOLLOW);
        int tier = Tier.of(BondStore.get(p.getUUID()));
        if (wantOn == off) {                                    // состояние меняется
            if (off) BondStore.removeFlag(p.getUUID(), FLAG_NOFOLLOW); else BondStore.addFlag(p.getUUID(), FLAG_NOFOLLOW);
            Speech.respond(p, Dialogue.pool("R", wantOn ? "followOn" : "followOff"), tier, 0);
            if (wantOn && tier < 3) Speech.whisper(p, "§7Он будет следовать за тобой, только когда связь дойдёт до уровня «Одержимость».");
        } else {
            Speech.respond(p, Dialogue.pool("R", wantOn ? "followOn" : "followOff"), tier, 0);
        }
    }

    public static void handle(ServerPlayer p, String order) {
        int bond = BondStore.get(p.getUUID());
        int tier = Tier.of(bond);

        if (order.equals("scenes")) {
            Speech.whisper(p, "§7Сцены пока не перенесены в Fabric-версию (нужны анимации игрока и камера).");
            return;
        }
        KnockerEntity k = Knockers.nearest(p, 64);
        if (k == null) {
            Speech.whisper(p, "§7Рядом нет никого, кто бы тебя услышал.");
            return;
        }
        if (order.equals("sit")) {
            if (ThreadLocalRandom.current().nextDouble() < SIT_CHANCE[tier]) {
                k.setSitting(true);
                Speech.respond(p, Dialogue.pool("R", "sitObey"), tier, 1);
            } else {
                Speech.respond(p, Dialogue.pool("R", "sitRefuse"), tier, 0);
            }
        } else if (order.equals("stand")) {
            if (k.isSitting()) {
                k.setSitting(false);
                Speech.respond(p, Dialogue.pool("R", "standUp"), tier, 0);
            } else {
                Speech.respond(p, Dialogue.pool("R", "alreadyStanding"), tier, 0);
            }
        }
    }
}
