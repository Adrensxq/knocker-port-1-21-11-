package com.knockerhorror.knocker.logic;

import com.knockerhorror.knocker.KnockerMod;
import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import com.knockerhorror.knocker.dialogue.ChatMatcher;
import com.knockerhorror.knocker.dialogue.Dialogue;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;

/** Реагирует на сообщения игрока в чате (dispatchChat) и обрабатывает «.bond». */
public final class ChatHandler {
    private ChatHandler() {}

    private static final double CHAT_RANGE = 24;
    private static final int CHAT_GAP = 30;
    private static final double FALLBACK_CHANCE = 0.5;
    private static final Map<UUID, Long> chatLast = new HashMap<>();

    /** ALLOW_CHAT_MESSAGE: команда «.bond» не уходит в общий чат. */
    public static boolean allowChat(PlayerChatMessage message, ServerPlayer sender, ChatType.Bound params) {
        String msg = message.signedContent().trim();
        if (msg.startsWith(".bond") && KnockerMod.server != null) {
            KnockerMod.server.execute(() -> bondCommand(sender, msg));
            return false;
        }
        return true;
    }

    public static void onChat(PlayerChatMessage message, ServerPlayer sender, ChatType.Bound params) {
        String raw = message.signedContent();
        if (KnockerMod.server != null) KnockerMod.server.execute(() -> dispatch(sender, raw));
    }

    /** .bond | .bond 300 | .bond +50 | .bond -50 */
    public static void bondCommand(ServerPlayer p, String msg) {
        String[] parts = msg.trim().split("\\s+");
        UUID id = p.getUUID();
        if (parts.length < 2) {
            showBond(p, "Связь: ");
            return;
        }
        String arg = parts[1];
        boolean relative = arg.startsWith("+") || arg.startsWith("-");
        int num;
        try {
            num = Integer.parseInt(arg.startsWith("+") ? arg.substring(1) : arg);
        } catch (NumberFormatException e) {
            Speech.whisper(p, "§cИспользование: .bond <значение>  или  .bond +<число>");
            return;
        }
        if (relative) BondStore.add(id, num); else BondStore.set(id, num);
        showBond(p, "Связь установлена: ");
    }

    public static void showBond(ServerPlayer p, String prefix) {
        int bond = BondStore.get(p.getUUID());
        int tier = Tier.of(bond);
        Speech.whisper(p, Tier.color(tier) + prefix + bond + "/" + Tier.MAX_BOND + " — " + Tier.NAMES[tier]);
    }

    private static void dispatch(ServerPlayer sender, String message) {
        try {
            String raw = message == null ? "" : message.trim();
            if (raw.isEmpty() || raw.startsWith("/") || raw.startsWith("!") || raw.startsWith(".")) return;

            long now = Scheduler.now();
            if (now < chatLast.getOrDefault(sender.getUUID(), 0L)) return;

            String text = ChatMatcher.normalize(raw);
            if (text.isEmpty()) return;
            boolean near = Knockers.nearest(sender, CHAT_RANGE) != null;

            ChatMatcher.Match m = Dialogue.matcher().match(text);
            if (!near && !m.anywhere()) return;      // слышит только если рядом (кроме «где ты», «помогите»)
            chatLast.put(sender.getUUID(), now + CHAT_GAP);

            if (m.recognized()) {
                runAction(sender, m.action());
            } else if (ThreadLocalRandom.current().nextDouble() < FALLBACK_CHANCE) {
                int tier = Tier.of(BondStore.get(sender.getUUID()));
                Speech.say(sender, Dialogue.pick(Dialogue.topPool("CHAT_FALLBACK").get(tier)) [0], tier, 20);
            }
        } catch (RuntimeException e) {
            KnockerMod.LOGGER.warn("Ошибка обработки чата", e);
        }
    }

    private static void runAction(ServerPlayer p, String action) {
        int tier = Tier.of(BondStore.get(p.getUUID()));
        if (action.startsWith("order:")) {
            Orders.handle(p, action.substring(6));
        } else if (action.equals("follow:on")) {
            Orders.follow(p, true);
        } else if (action.equals("follow:off")) {
            Orders.follow(p, false);
        } else if (action.equals("bread")) {
            Speech.say(p, Dialogue.pick(Dialogue.topPool("BREAD_LINES").get(tier))[0], tier, 0);
        } else if (action.startsWith("todo:")) {
            Speech.whisper(p, "§7(эта возможность ещё не перенесена в Fabric-версию: " + action.substring(5) + ")");
        } else {
            Categories.handle(p, action);
        }
    }
}
