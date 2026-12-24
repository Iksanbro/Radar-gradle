package com.radar.bathhouse.board;

import com.radar.bathhouse.block.BathGaugeBlockEntity;
import com.radar.bathhouse.climate.Rooms;
import com.radar.bathhouse.plunge.PlungeControllerBlockEntity;
import com.radar.bathhouse.registry.ModBlockEntities;
import com.radar.bathhouse.registry.ModSounds;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Finds the bath and the plunge that the board is about and keeps the page up to date while somebody is there to read it. */
public class BathBoardBlockEntity extends BlockEntity {
    /** How far the instruments may be away, in blocks. */
    public static final int REACH = 12;
    private static final int INTERVAL = 40;
    private static final double READING_DISTANCE = 16.0;
    /** A plunge has to be looked for among the block entities around: not every time. */
    private static final int SEARCH_INTERVAL = 5;
    private static final float MILLIS_PER_TICK = 50.0F;
    private static final float LONG_AGO = 1.0E6F;

    private final int phase;
    private BoardWriter.Topic topic = BoardWriter.Topic.FIRST;
    private BoardPage page = BoardPage.BLANK;
    @Nullable
    private BlockPos plungeAt;
    private int updates;
    /** When this page was begun, on clients; in real time, because the game may stand still behind a teaching scene. */
    private long writtenAt;

    public BathBoardBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BATH_BOARD.get(), pos, state);
        this.phase = Math.floorMod(pos.hashCode(), INTERVAL);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BathBoardBlockEntity board) {
        if ((level.getGameTime() + board.phase) % INTERVAL == 0
                && level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, READING_DISTANCE)) {
            board.write();
        }
    }

    /** Turns the pages, by one step at a time; after the last one comes the first. */
    public void turn(int step) {
        BoardWriter writer = writer();
        List<BoardWriter.Topic> topics = writer.topics();
        topic = topics.get(Math.floorMod(Math.max(0, topics.indexOf(topic)) + step, topics.size()));
        setChanged();
        write(writer);
        if (level instanceof ServerLevel server) {
            Vec3 middle = middle();
            server.playSound(null, middle.x, middle.y, middle.z, ModSounds.CHALK.get(), SoundSource.BLOCKS, 0.9F, 0.95F + level.random.nextFloat() * 0.1F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.WHITE_CONCRETE_POWDER.defaultBlockState()),
                    middle.x, middle.y - 0.1, middle.z, 5, 0.3, 0.2, 0.3, 0.0);
        }
    }

    /** Writes down how things stand now. */
    public void write() {
        write(writer());
    }

    private void write(BoardWriter writer) {
        List<BoardWriter.Topic> topics = writer.topics();
        if (!topics.contains(topic)) {
            topic = topics.getFirst(); // that stove or plunge is gone
        }
        BoardPage now = writer.write(topic);
        if (!now.equals(page) && level instanceof ServerLevel server) {
            page = now;
            server.getChunkSource().blockChanged(worldPosition);
        }
    }

    private BoardWriter writer() {
        if (updates++ % SEARCH_INTERVAL == 0 || plunge() == null) {
            plungeAt = findPlunge();
        }
        return new BoardWriter(level, gauge(), plunge());
    }

    /** The gauge of the room the board hangs in, or else the nearest one. */
    @Nullable
    public BathGaugeBlockEntity gauge() {
        if (level == null) {
            return null;
        }
        BathGaugeBlockEntity gauge = Rooms.at(level, worldPosition);
        double distance = REACH * REACH;
        if (gauge == null) {
            for (BathGaugeBlockEntity other : Rooms.gauges(level)) {
                if (other.getBlockPos().distSqr(worldPosition) <= distance) {
                    distance = other.getBlockPos().distSqr(worldPosition);
                    gauge = other.mainGauge();
                }
            }
        }
        return gauge;
    }

    @Nullable
    public PlungeControllerBlockEntity plunge() {
        return level != null && plungeAt != null && level.isLoaded(plungeAt) && level.getBlockEntity(plungeAt) instanceof PlungeControllerBlockEntity plunge ? plunge : null;
    }

    /** The nearest thermometer of a plunge, whether that works or not. */
    @Nullable
    private BlockPos findPlunge() {
        if (level == null) {
            return null;
        }
        BlockPos nearest = null;
        double distance = REACH * REACH;
        for (int x = SectionPos.blockToSectionCoord(worldPosition.getX() - REACH); x <= SectionPos.blockToSectionCoord(worldPosition.getX() + REACH); x++) {
            for (int z = SectionPos.blockToSectionCoord(worldPosition.getZ() - REACH); z <= SectionPos.blockToSectionCoord(worldPosition.getZ() + REACH); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity other : chunk.getBlockEntities().values()) {
                    if (other instanceof PlungeControllerBlockEntity && other.getBlockPos().distSqr(worldPosition) <= distance) {
                        distance = other.getBlockPos().distSqr(worldPosition);
                        nearest = other.getBlockPos();
                    }
                }
            }
        }
        return nearest;
    }

    /** Of both halves together. */
    private Vec3 middle() {
        Vec3 right = Vec3.atLowerCornerOf(getBlockState().getValue(BathBoardBlock.FACING).getCounterClockWise().getNormal());
        return Vec3.atCenterOf(worldPosition).add(right.scale(0.5));
    }

    // ------------------------------------------------------------------------------------------------ clients

    public BoardPage page() {
        return page;
    }

    /** On a client: puts a page on the board. A new one is written out before one's eyes. */
    public void show(BoardPage shown) {
        if (level != null && !shown.isSamePage(page)) {
            writtenAt = Util.getMillis();
        }
        page = shown;
    }

    /** Ticks since this page was begun. */
    public float age() {
        return writtenAt == 0L ? LONG_AGO : (Util.getMillis() - writtenAt) / MILLIS_PER_TICK;
    }

    // ------------------------------------------------------------------------------------------------ saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Topic", topic.kind().name());
        tag.putInt("TopicIndex", topic.index());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Topic")) {
            topic = BoardWriter.Topic.of(tag.getString("Topic"), tag.getInt("TopicIndex"));
        }
        if (tag.contains("Page")) {
            BoardPage.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Page")).result().ifPresent(this::show);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        BoardPage.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), page).result().ifPresent(written -> tag.put("Page", written));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
