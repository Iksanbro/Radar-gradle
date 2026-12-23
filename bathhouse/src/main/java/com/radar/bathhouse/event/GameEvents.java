package com.radar.bathhouse.event;

import com.radar.bathhouse.Bathhouse;
import com.radar.bathhouse.block.TakesItems;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.plunge.PlungeRegistry;
import com.radar.bathhouse.registry.ModEffects;
import com.radar.bathhouse.registry.ModTags;
import com.radar.bathhouse.session.BathSessionTracker;
import com.radar.bathhouse.session.PlungeTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Bathhouse.MOD_ID)
public final class GameEvents {
    private GameEvents() {
    }

    /**
     * Cleansing (mist hall): poison and wither hurt 30 % less. Toxins (its failed-steaming inverse): 15 % more.
     */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(Tags.DamageTypes.IS_POISON) && !event.getSource().is(DamageTypes.WITHER)) {
            return;
        }
        float amount = event.getAmount();
        if (event.getEntity().hasEffect(ModEffects.CLEANSING)) {
            amount *= ModEffects.CLEANSING_POISON_DAMAGE;
        }
        if (event.getEntity().hasEffect(ModEffects.TOXINS)) {
            amount *= ModEffects.TOXINS_POISON_DAMAGE;
        }
        event.setAmount(amount);
    }

    /** Unsteadiness (failed steam lodge): knockback +5 % — Steadfastness (+10 % resistance) inverted at half strength. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity().hasEffect(ModEffects.UNSTEADINESS)) {
            event.setStrength(event.getStrength() * ModEffects.UNSTEADINESS_KNOCKBACK);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (now % 200 == 0) {
            BathSessionTracker.cleanup(now);
            PlungeTracker.cleanup(now);
        }
    }

    /**
     * Sneaking with something in hand normally bypasses the clicked block. Stoves and heaters want that click: it loads
     * the whole stack at once, and with an empty hand it takes a stone out.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive() || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof TakesItems block)) {
            return;
        }
        if (event.getUseBlock().isDefault() && block.takesWhileSneaking(player.getItemInHand(block.usefulHand(player, event.getHand())))) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.shouldUpdateStaticData()) {
            ModTags.onTagsLoaded();
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlungeTracker.beforeTick(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlungeTracker.tick(player);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlungeTracker.forget(player);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        Rooms.forget(event.getLevel());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BathSessionTracker.clear();
        PlungeTracker.clear();
        PlungeRegistry.clear();
        Rooms.clear();
    }
}
