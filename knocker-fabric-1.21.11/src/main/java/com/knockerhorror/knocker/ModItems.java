package com.knockerhorror.knocker;

import com.knockerhorror.knocker.bond.BondStore;
import com.knockerhorror.knocker.bond.Tier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class ModItems {
    private ModItems() {}

    public static Item WHISPER;

    /**
     * «Шёпот» (в Bedrock — scary:whisper). Там ПКМ открывал большое меню со всеми действиями.
     * В этой версии пока показывает уровень привязанности; полноценный экран — в списке задач.
     */
    public static class WhisperItem extends Item {
        public WhisperItem(Properties properties) { super(properties); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) {
                int bond = BondStore.get(sp.getUUID());
                int tier = Tier.of(bond);
                sp.sendSystemMessage(Component.literal("§8[ Кнокер ]  " + Tier.color(tier)
                        + "Связь: " + bond + "/" + Tier.MAX_BOND + "  —  " + Tier.LABELS[tier]));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static void register() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, KnockerMod.id("whisper"));
        WHISPER = Registry.register(BuiltInRegistries.ITEM, key,
                new WhisperItem(new Item.Properties().setId(key).stacksTo(1)));

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(WHISPER));
    }
}
