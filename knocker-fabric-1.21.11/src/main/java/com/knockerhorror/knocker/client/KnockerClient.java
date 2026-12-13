package com.knockerhorror.knocker.client;

import com.knockerhorror.knocker.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class KnockerClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // GeckoLib 5: при передаче EntityType модель/анимации/текстура ищутся по id сущности
        EntityRendererRegistry.register(ModEntities.KNOCKER, ctx -> new GeoEntityRenderer<>(ctx, ModEntities.KNOCKER));
        EntityRendererRegistry.register(ModEntities.SHARFIK, ctx -> new GeoEntityRenderer<>(ctx, ModEntities.SHARFIK));
    }
}
