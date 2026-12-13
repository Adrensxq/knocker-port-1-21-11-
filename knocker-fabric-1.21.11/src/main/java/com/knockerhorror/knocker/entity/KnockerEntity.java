package com.knockerhorror.knocker.entity;

import com.knockerhorror.knocker.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
// GeckoLib 5 — если какой-то import не находится, используйте «Import class» в IDE (пакеты менялись между 4 и 5)
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Кнокер (knocker:obsesion_for_you). Модель, анимации и текстура лежат в assets/knocker под именем obsesion_for_you. */
public class KnockerEntity extends PathfinderMob implements GeoEntity {

    private static final EntityDataAccessor<Boolean> SITTING =
            SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> COMPANION =
            SynchedEntityData.defineId(KnockerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.knocker.base_idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.knocker.base_walk");
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("animation.knoker-poses-sit");

    private static final int SIT_MAX_TICKS = 2400;      // сам встаёт через ~2 минуты

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int sitUntil = 0;
    private int guardianUntil = 0;
    private boolean lying = false;

    public KnockerEntity(EntityType<? extends KnockerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation nav) nav.setCanOpenDoors(true);
    }

    /** health 200, speed 0.24, follow range 48, knockback resistance 1 — значения из Bedrock-сущности. */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SITTING, false);
        builder.define(COMPANION, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // режим «охранник» после «помоги»: бьёт монстров рядом
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true) {
            @Override public boolean canUse() { return isGuardian() && super.canUse(); }
            @Override public boolean canContinueToUse() { return isGuardian() && super.canContinueToUse(); }
        });
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, true) {
            @Override public boolean canUse() { return isGuardian() && super.canUse(); }
        });
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new StalkPlayerGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // ── состояние ──
    public boolean isSitting() { return entityData.get(SITTING); }

    public void setSitting(boolean sitting) {
        entityData.set(SITTING, sitting);
        sitUntil = sitting ? tickCount + SIT_MAX_TICKS : 0;
        if (sitting) getNavigation().stop();
    }

    public boolean isCompanion() { return entityData.get(COMPANION); }
    public void setCompanion(boolean v) { if (isCompanion() != v) entityData.set(COMPANION, v); }

    public boolean isGuardian() { return tickCount < guardianUntil; }
    public void startGuardian(int ticks) { guardianUntil = tickCount + ticks; }

    /** Занят чем-то особенным (сцена, лежание на кровати и т.п.) — преследование не мешает. */
    public boolean isBusy() { return lying; }
    public void stopLying() { lying = false; }

    public static boolean isNight(ServerLevel level) {
        long t = level.getDayTime() % 24000L;
        return t >= 13000 && t <= 23000;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isSitting();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            if (isSitting() && tickCount >= sitUntil) setSitting(false);
            // днём он «растворяется», если не ходит за игроком (события dag/nacht в Bedrock-сущности)
            boolean hide = !isNight(sl) && !isCompanion();
            if (isInvisible() != hide) setInvisible(hide);
        }
    }

    // ── звуки ──
    private static SoundEvent snd(String n) { return ModSounds.get(n); }
    @Override protected SoundEvent getAmbientSound() { return snd("mob.scary_knocker.breath"); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return snd("mob.scary_knocker.hit"); }
    @Override protected SoundEvent getDeathSound() { return snd("mob.scary_knocker.death"); }

    // ── GeckoLib ──
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("base", 5, state -> {
            if (isSitting()) return state.setAndContinue(SIT);
            if (state.isMoving()) return state.setAndContinue(WALK);
            return state.setAndContinue(IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }
}
