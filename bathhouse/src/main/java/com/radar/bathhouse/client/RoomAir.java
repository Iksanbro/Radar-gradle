package com.radar.bathhouse.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.radar.bathhouse.BathConfig;
import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.GaugeReading;
import com.radar.bathhouse.climate.RoomScan;
import com.radar.bathhouse.climate.RoomScanner;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.registry.ModParticles;
import com.radar.bathhouse.stove.Flue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Shows what is in the air of a bath. Smoke gathers under the ceiling and sinks lower the more there is of it; it pours
 * out of open doors, windows and flues; and whoever stands in it sees less far. Steam does the same, only white and thin.
 */
final class RoomAir {
    /** Rooms further away than this are not shown, blocks. */
    private static final double NEAR = 24.0;
    private static final int SCAN_TICKS = 40;
    /** Average life of a puff, ticks. */
    private static final float LIFE = 80.0F;
    private static final int MOST_PUFFS = 150;
    private static final Map<BathGaugeBlockEntity, View> VIEWS = new WeakHashMap<>();

    /** How thick smoke and steam are around the eyes, 0..1; they thicken and clear within a second. */
    private static float smoke;
    private static float oldSmoke;
    private static float steam;
    private static float oldSteam;

    /**
     * A room as the client sees it.
     *
     * @param outlets where its air comes out
     */
    private record View(RoomScan room, List<Outlet> outlets, long seen) {
    }

    private record Outlet(Vec3 at, Direction side) {
    }

    private RoomAir() {
    }

    // ------------------------------------------------------------------------------------------------ every tick

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            VIEWS.clear();
            smoke = oldSmoke = steam = oldSteam = 0.0F;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        float smokeHere = 0.0F;
        float steamHere = 0.0F;
        for (BathGaugeBlockEntity gauge : Rooms.gauges(level)) {
            float gray = smoke(gauge.reading());
            float white = steam(gauge.reading());
            if (gray <= 0.0F && white <= 0.0F || gauge.getBlockPos().distToCenterSqr(eye) > NEAR * NEAR) {
                continue;
            }
            View view = look(level, gauge);
            if (view == null || !gauge.getBlockPos().equals(view.room().mainGauge())) {
                continue; // no room, or another gauge shows it
            }
            fill(minecraft, level, view, gray, white);
            if (view.room().contains(eye.x, eye.y, eye.z)) {
                smokeHere = Math.max(smokeHere, gray);
                steamHere = Math.max(steamHere, white);
            }
        }
        oldSmoke = smoke;
        oldSteam = steam;
        smoke = Mth.approach(smoke, smokeHere, 0.05F);
        steam = Mth.approach(steam, steamHere, 0.05F);
    }

    /** A little smoke is not worth showing. */
    private static float smoke(GaugeReading reading) {
        return reading.smoke() <= 2 ? 0.0F : reading.smoke() / 100.0F;
    }

    /** Steam shows in warm and very humid air only. */
    private static float steam(GaugeReading reading) {
        return Mth.clamp((reading.humidity() - 70) / 25.0F, 0.0F, 1.0F) * Mth.clamp((reading.temperature() - 25) / 10.0F, 0.0F, 1.0F);
    }

    private static View look(ClientLevel level, BathGaugeBlockEntity gauge) {
        View view = VIEWS.get(gauge);
        long now = level.getGameTime();
        if (view != null && now >= view.seen() && now - view.seen() < SCAN_TICKS) {
            return view;
        }
        RoomScan room = RoomScanner.scanAir(level, gauge.getBlockPos(), BathConfig.MAX_ROOM_VOLUME.get());
        if (room.enclosed()) {
            view = new View(room, outlets(level, room), now);
        } else if (view != null) {
            view = new View(view.room(), view.outlets(), now); // a hole in the wall: for a while the air is still there
        }
        if (view != null) {
            VIEWS.put(gauge, view);
        }
        return view;
    }

    private static List<Outlet> outlets(ClientLevel level, RoomScan room) {
        List<Outlet> outlets = new ArrayList<>();
        for (BlockPos pos : room.openVents()) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                continue; // it goes out at the top
            }
            for (Direction side : Direction.values()) {
                BlockPos out = pos.relative(side);
                if (room.contains(pos.relative(side.getOpposite())) && !room.contains(out) && level.getBlockState(out).getCollisionShape(level, out).isEmpty()) {
                    outlets.add(new Outlet(Vec3.atCenterOf(pos).add(side.getStepX() * 0.6, side.getStepY() * 0.6 + 0.2, side.getStepZ() * 0.6), side));
                }
            }
        }
        for (BlockPos pos : room.draftFlues()) {
            for (Flue.Opening opening : Flue.through(level, pos).openings()) {
                Direction side = opening.side();
                if (opening.clear() && opening.open() && !room.contains(opening.cell())) {
                    outlets.add(new Outlet(Vec3.atCenterOf(opening.cell().relative(side.getOpposite()))
                            .add(side.getStepX() * 0.55, side.getStepY() * 0.5, side.getStepZ() * 0.55), side));
                }
            }
        }
        return outlets;
    }

    // ------------------------------------------------------------------------------------------------ puffs

    private static void fill(Minecraft minecraft, ClientLevel level, View view, float gray, float white) {
        ParticleStatus setting = minecraft.options.particles().get();
        float share = ClientConfig.HAZE.get().floatValue() * (setting == ParticleStatus.ALL ? 1.0F : setting == ParticleStatus.DECREASED ? 0.6F : 0.35F);
        int volume = view.room().volume();
        if (gray > 0.0F) {
            for (int i = often(level.random, Math.min(MOST_PUFFS, volume * (0.3F + 1.4F * gray)) * share / LIFE); i > 0; i--) {
                Vec3 at = place(level.random, view.room(), 0.2F + 1.1F * gray);
                if (at != null && puff(minecraft, ModParticles.SMOKE.get(), at, 0.004) instanceof HazeParticle puff) {
                    puff.look(0.6F + level.random.nextFloat() * 0.45F, 0.42F + 0.24F * gray, 0.62F - 0.36F * gray + level.random.nextFloat() * 0.08F,
                            (int) (LIFE * (0.75F + level.random.nextFloat() * 0.5F)));
                }
            }
            for (Outlet outlet : view.outlets()) {
                if (level.random.nextFloat() < gray * 0.5F) {
                    Direction side = outlet.side();
                    level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                            outlet.at().x + level.random.nextGaussian() * 0.08, outlet.at().y, outlet.at().z + level.random.nextGaussian() * 0.08,
                            side.getStepX() * 0.03, side == Direction.DOWN ? 0.0 : 0.03, side.getStepZ() * 0.03);
                }
            }
        }
        if (white > 0.0F) {
            for (int i = often(level.random, Math.min(MOST_PUFFS / 2, volume * 0.5F * white) * share / LIFE); i > 0; i--) {
                Vec3 at = place(level.random, view.room(), 1.0F);
                if (at != null && puff(minecraft, ModParticles.STEAM.get(), at, 0.004) instanceof HazeParticle puff) {
                    puff.look(0.65F + level.random.nextFloat() * 0.4F, 0.26F + 0.10F * white, 0.95F, (int) (LIFE * (0.75F + level.random.nextFloat() * 0.5F)));
                }
            }
        }
    }

    /** So many times on average. */
    private static int often(RandomSource random, float times) {
        int whole = Mth.floor(times);
        return whole + (random.nextFloat() < times - whole ? 1 : 0);
    }

    private static Object puff(Minecraft minecraft, SimpleParticleType type, Vec3 at, double speed) {
        RandomSource random = minecraft.level.random;
        return minecraft.particleEngine.createParticle(type, at.x, at.y, at.z,
                random.nextGaussian() * speed, random.nextGaussian() * speed * 0.3, random.nextGaussian() * speed);
    }

    /** A place in the upper part of the room; null if by chance none was found. */
    private static Vec3 place(RandomSource random, RoomScan room, float part) {
        AABB bounds = room.bounds();
        long[] cells = room.cells();
        if (bounds == null || cells.length == 0) {
            return null;
        }
        for (int tries = 0; tries < 6; tries++) {
            long cell = cells[random.nextInt(cells.length)];
            double y = BlockPos.getY(cell) + 0.25 + random.nextDouble() * 0.5;
            if (bounds.maxY - y <= part * (bounds.maxY - bounds.minY)) {
                return new Vec3(BlockPos.getX(cell) + 0.3 + random.nextDouble() * 0.4, y, BlockPos.getZ(cell) + 0.3 + random.nextDouble() * 0.4);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ fog

    /** How far one can see, blocks. */
    private static float sight(float smoke, float steam) {
        float throughSmoke = 3.6F + 21.0F * (1.0F - smoke) * (1.0F - smoke);
        float throughSteam = 14.0F + 16.0F * (1.0F - steam);
        return smoke > 0.0F ? steam > 0.0F ? Math.min(throughSmoke, throughSteam) : throughSmoke : throughSteam;
    }

    /** How much of the haze is there yet when one has just come in, or while there is only a trace of it. */
    private static float presence(float smoke, float steam) {
        return Mth.clamp(Math.max(smoke / 0.08F, steam / 0.3F), 0.0F, 1.0F);
    }

    static void fog(ViewportEvent.RenderFog event) {
        float gray = Mth.lerp((float) event.getPartialTick(), oldSmoke, smoke);
        float white = Mth.lerp((float) event.getPartialTick(), oldSteam, steam);
        float presence = presence(gray, white);
        if (presence <= 0.0F || event.getType() != FogType.NONE || !ClientConfig.FOG.get()) {
            return;
        }
        float usual = event.getFarPlaneDistance();
        float far = Mth.lerp(presence, Math.min(usual, 96.0F), sight(gray, white));
        if (far < usual) {
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * -0.1F));
            event.setFarPlaneDistance(far);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
        }
    }

    static void fogColor(ViewportEvent.ComputeFogColor event) {
        float gray = Mth.lerp((float) event.getPartialTick(), oldSmoke, smoke);
        float white = Mth.lerp((float) event.getPartialTick(), oldSteam, steam);
        float presence = presence(gray, white);
        ClientLevel level = Minecraft.getInstance().level;
        if (presence <= 0.0F || level == null || event.getCamera().getFluidInCamera() != FogType.NONE || !ClientConfig.FOG.get()) {
            return;
        }
        BlockPos eye = event.getCamera().getBlockPosition();
        float light = Math.max(level.getBrightness(LightLayer.BLOCK, eye) / 15.0F, level.getBrightness(LightLayer.SKY, eye) / 15.0F * level.getSkyDarken(1.0F));
        float shade = (0.58F - 0.30F * gray) * (gray / (gray + white)) + 0.85F * (white / (gray + white));
        shade *= 0.12F + 0.88F * light * light;
        event.setRed(Mth.lerp(presence, event.getRed(), shade));
        event.setGreen(Mth.lerp(presence, event.getGreen(), shade));
        event.setBlue(Mth.lerp(presence, event.getBlue(), shade * 1.02F));
    }
}
