package com.knockerhorror.knocker;

import com.knockerhorror.knocker.entity.KnockerEntity;
import com.knockerhorror.knocker.entity.SharfikEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {}

    // id сущностей совпадают с Bedrock-версией: knocker:obsesion_for_you и knocker:sharfik.
    // GeckoLib ищет модель/текстуру/анимации по этому id (см. assets/knocker/geckolib/...).
    public static final ResourceKey<EntityType<?>> KNOCKER_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, KnockerMod.id("obsesion_for_you"));
    public static final ResourceKey<EntityType<?>> SHARFIK_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, KnockerMod.id("sharfik"));

    public static EntityType<KnockerEntity> KNOCKER;
    public static EntityType<SharfikEntity> SHARFIK;

    public static void register() {
        // MobCategory.MISC — такие мобы не деспавнятся и не считаются в лимитах спавна
        KNOCKER = Registry.register(BuiltInRegistries.ENTITY_TYPE, KNOCKER_KEY,
                EntityType.Builder.of(KnockerEntity::new, MobCategory.MISC)
                        .sized(0.6f, 1.7f).eyeHeight(1.5f).clientTrackingRange(10).fireImmune()
                        .build(KNOCKER_KEY));
        SHARFIK = Registry.register(BuiltInRegistries.ENTITY_TYPE, SHARFIK_KEY,
                EntityType.Builder.of(SharfikEntity::new, MobCategory.MISC)
                        .sized(0.6f, 1.2f).clientTrackingRange(8)
                        .build(SHARFIK_KEY));

        FabricDefaultAttributeRegistry.register(KNOCKER, KnockerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SHARFIK, SharfikEntity.createAttributes());
    }
}
