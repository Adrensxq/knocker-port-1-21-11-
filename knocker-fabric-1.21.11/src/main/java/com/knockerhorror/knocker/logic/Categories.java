package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import com.knockerhorror.knocker.dialogue.Dialogue;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerPlayer;

/** Порт handleCategory: ответ по категории + «память» (помнит «уходи» и «я тебя люблю») + вызов Кнокера. */
public final class Categories {
    private Categories() {}

    public static void handle(ServerPlayer p, String category) {
        UUID id = p.getUUID();
        int tier = Tier.of(BondStore.get(id));
        int gain = Dialogue.gain(category);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        boolean custom = category.startsWith("customOpt");

        if (!category.equals("goAway") && !category.equals("pleaseLeave") && !category.equals("sorry") && !custom
                && BondStore.hasFlag(id, "k_said_goaway")) {
            BondStore.removeFlag(id, "k_said_goaway");
            Speech.speak(p, Dialogue.pick(Dialogue.pool("R", "rememberGoAway"), tier), tier);
            if (gain > 0) BondStore.add(id, gain);
            return;
        }
        if (!category.equals("iLoveYou") && !custom && BondStore.hasFlag(id, "k_said_iloveyou")) {
            BondStore.removeFlag(id, "k_said_iloveyou");
            if (rnd.nextDouble() < 0.40) {
                Speech.speak(p, Dialogue.pick(Dialogue.pool("R", "rememberILoveYou"), tier), tier);
                if (gain > 0) BondStore.add(id, gain);
                return;
            }
        }
        if (category.equals("goAway") || category.equals("pleaseLeave")) BondStore.addFlag(id, "k_said_goaway");
        if (category.equals("iLoveYou")) BondStore.addFlag(id, "k_said_iloveyou");

        if (category.equals("findMe") || category.equals("help")) {
            Summoning.bring(p, category.equals("help"));
        }

        List<List<String[]>> pool = Dialogue.pool("R", category);
        if (pool == null) return;
        Speech.respond(p, pool, tier, gain);
        if (category.equals("customOpt1")) BondStore.add(id, -5);
    }
}
