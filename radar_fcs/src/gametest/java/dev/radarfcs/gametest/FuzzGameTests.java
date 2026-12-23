package dev.radarfcs.gametest;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.radarfcs.FcsMod;
import dev.radarfcs.block.AutopilotBlockEntity;
import dev.radarfcs.block.DockingControllerBlockEntity;
import dev.radarfcs.block.FireControlBlockEntity;
import dev.radarfcs.block.IffTransponderBlockEntity;
import dev.radarfcs.block.RadarLinkBlock;
import dev.radarfcs.block.RadarLinkBlockEntity;
import dev.radarfcs.core.EngageSettings;
import dev.radarfcs.fcs.GunSettings;
import dev.radarfcs.fcs.MountState;
import dev.radarfcs.fcs.SettingsNbt;
import dev.radarfcs.fcs.Status;
import dev.radarfcs.link.LinkRegistry;
import dev.radarfcs.net.AutopilotPayloads;
import dev.radarfcs.net.BeaconPayloads;
import dev.radarfcs.net.CameraPayloads;
import dev.radarfcs.net.DesignatorPayloads;
import dev.radarfcs.net.DockingPayloads;
import dev.radarfcs.net.FcsCommandPayload;
import dev.radarfcs.net.FcsSettingsPayload;
import dev.radarfcs.net.GunPayloads;
import dev.radarfcs.net.MonitorCommandPayload;
import dev.radarfcs.net.RocketNosePayloads;
import dev.radarfcs.net.TransponderPayloads;
import dev.radarfcs.registry.FcsRegistry;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistration;

/**
 * Стресс-тесты случайными данными: пакеты клиента со случайным содержимым (в том числе NaN, бесконечности, крайние числа,
 * чужие позиции), испорченный NBT блоков, случайные клики всеми предметами мода по всем его блокам, случайные перестройки
 * сетей с мостами (сравнение с независимой моделью). Ничего не должно падать, а мусор - попадать в сохранения.
 */
@GameTestHolder(FcsMod.MODID)
@PrefixGameTestTemplate(false)
public class FuzzGameTests {
    private static final String ARENA = "arena";

    @BeforeBatch(batch = "fuzz_packets") public static void bPackets(ServerLevel l) { FcsGameTests.direct(l, 60); }
    @AfterBatch(batch = "fuzz_packets") public static void aPackets(ServerLevel l) { end(l); }
    @BeforeBatch(batch = "fuzz_nbt") public static void bNbt(ServerLevel l) { FcsGameTests.direct(l, 60); }
    @AfterBatch(batch = "fuzz_nbt") public static void aNbt(ServerLevel l) { FcsGameTests.cleanup(l); }
    @BeforeBatch(batch = "fuzz_clicks") public static void bClicks(ServerLevel l) { FcsGameTests.direct(l, 60); }
    @AfterBatch(batch = "fuzz_clicks") public static void aClicks(ServerLevel l) { end(l); }
    @BeforeBatch(batch = "fuzz_bridges") public static void bBridges(ServerLevel l) { FcsGameTests.direct(l, 60); }
    @AfterBatch(batch = "fuzz_bridges") public static void aBridges(ServerLevel l) { FcsGameTests.cleanup(l); }

    /** Все пакеты клиент -> сервер (полнота списка проверяется по реестру NeoForge). */
    private static final List<Class<? extends CustomPacketPayload>> PACKETS = List.of(FcsSettingsPayload.class, FcsCommandPayload.class,
            MonitorCommandPayload.class, GunPayloads.Save.class, BeaconPayloads.Save.class, AutopilotPayloads.Save.class,
            TransponderPayloads.Save.class, DockingPayloads.Save.class, RocketNosePayloads.SaveHeat.class, RocketNosePayloads.SaveNet.class,
            DesignatorPayloads.Fire.class, DesignatorPayloads.Exclude.class, CameraPayloads.View.class, CameraPayloads.Control.class,
            CameraPayloads.Designate.class, CameraPayloads.Stop.class, CameraPayloads.Guns.class, CameraPayloads.Rename.class);

    // ------------------------------------------------------------------- случайные данные

    private static final int[] INTS = {0, 1, -1, 2, 3, 5, 7, 8, 16, 20, 64, 99, 100, 128, 1000, 4096, 65535, 65536, 1 << 20, -20, -1000,
            Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE - 1};
    private static final double[] DOUBLES = {0, -0.0, 0.5, 1, -1, 10, 64, 89.999, 90, 180, -180, 360, 1e5, 3e7, -3e7, 1e9, 1e18, 1e300, -1e300,
            Double.MIN_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
    private static final String[] STRINGS = {"", " ", "a", "*", "**", "minecraft:*", "minecraft:zombie", "minecraft:husk", "#minecraft:undead",
            "%s", "%1$s %n", "\u00a7c\u00a7k", "\u0000", "[", "(?:", "\\", "{\"text\":\"x\"}", "NaN", "-1", "1;2;3;x", "1e400;NaN;9;n", ";;;;", "PORT",
            "PLUG", "AUTO", "BURST", "SINGLE", "RADIUS", "SUBLEVEL", "HOVER", "ORBIT", "\uD83D\uDE80", "\uD83D", "x".repeat(64), "x".repeat(200),
            "\u044f".repeat(40)};

    private static int anyInt(Random r) {
        return r.nextInt(3) == 0 ? r.nextInt(40) - 5 : INTS[r.nextInt(INTS.length)];
    }

    private static double anyDouble(Random r) {
        return r.nextInt(3) == 0 ? r.nextGaussian() * 200 : DOUBLES[r.nextInt(DOUBLES.length)];
    }

    private static String anyString(Random r) {
        return r.nextInt(6) == 0 ? new UUID(r.nextLong(), r.nextLong()).toString() : STRINGS[r.nextInt(STRINGS.length)];
    }

    /** Случайное значение: обычно того же типа, что old, иногда - другого. */
    private static Tag anyTag(Random r, Tag old, int depth) {
        int type = old == null || r.nextInt(6) == 0 ? r.nextInt(12) : old.getId();
        return switch (type) {
            case Tag.TAG_BYTE -> ByteTag.valueOf((byte) anyInt(r));
            case Tag.TAG_LONG -> LongTag.valueOf(r.nextBoolean() ? r.nextLong() : anyInt(r));
            case Tag.TAG_FLOAT -> FloatTag.valueOf((float) anyDouble(r));
            case Tag.TAG_DOUBLE -> DoubleTag.valueOf(anyDouble(r));
            case Tag.TAG_STRING -> StringTag.valueOf(anyString(r));
            case Tag.TAG_BYTE_ARRAY -> {
                byte[] b = new byte[r.nextInt(20)];
                r.nextBytes(b);
                yield new ByteArrayTag(b);
            }
            case Tag.TAG_INT_ARRAY -> {
                if (old instanceof IntArrayTag o && r.nextBoolean()) {                // позиция или UUID: рядом с прежним
                    int[] a = o.getAsIntArray().clone();
                    if (a.length > 0) a[r.nextInt(a.length)] += r.nextInt(7) - 3;
                    yield new IntArrayTag(a);
                }
                int[] a = new int[r.nextInt(20)];
                for (int i = 0; i < a.length; i++) a[i] = anyInt(r);
                yield new IntArrayTag(a);
            }
            case Tag.TAG_LIST -> {
                ListTag l = new ListTag();
                Tag item = old instanceof ListTag ol && !ol.isEmpty() ? ol.get(0) : null;
                int kind = item == null ? r.nextInt(3) : -1;
                int n = r.nextInt(8) == 0 ? 600 : r.nextInt(12);
                for (int i = 0; i < n; i++) {
                    Tag v = switch (kind) {
                        case 0 -> StringTag.valueOf(anyString(r));
                        case 1 -> DoubleTag.valueOf(anyDouble(r));
                        case 2 -> new CompoundTag();
                        default -> item instanceof CompoundTag c ? mutate(c.copy(), r, depth + 1) : sameType(r, item);
                    };
                    if (v != null) l.add(v);
                }
                yield l;
            }
            case Tag.TAG_COMPOUND -> old instanceof CompoundTag c && depth < 4 ? mutate(c.copy(), r, depth + 1) : new CompoundTag();
            default -> IntTag.valueOf(anyInt(r));
        };
    }

    private static Tag sameType(Random r, Tag item) {
        return switch (item.getId()) {
            case Tag.TAG_STRING -> StringTag.valueOf(anyString(r));
            case Tag.TAG_DOUBLE -> DoubleTag.valueOf(anyDouble(r));
            case Tag.TAG_FLOAT -> FloatTag.valueOf((float) anyDouble(r));
            case Tag.TAG_INT -> IntTag.valueOf(anyInt(r));
            case Tag.TAG_LONG -> LongTag.valueOf(r.nextLong());
            default -> item.copy();
        };
    }

    /** Кинетика Create (скорость, источник, сеть вращения): это не наши данные, их портить нечестно. */
    private static final Set<String> CREATE_KEYS = Set.of("Speed", "Sequence", "NeedsSpeedUpdate", "Source", "Network");

    /** Испортить около трети значений тега (и иногда удалить). */
    private static CompoundTag mutate(CompoundTag t, Random r, int depth) {
        boolean kinetic = t.contains("Speed");
        for (String k : new ArrayList<>(t.getAllKeys())) {
            if (k.equals("id") || k.equals("x") || k.equals("y") || k.equals("z")) continue;
            if (kinetic && CREATE_KEYS.contains(k)) continue;
            if (t.get(k) instanceof CompoundTag c && c.contains("Speed")) {           // вторая кинетика (кольцо, шестерня)
                t.put(k, mutate(c.copy(), r, depth + 1));
                continue;
            }
            int d = r.nextInt(12);
            if (d < 4) t.put(k, anyTag(r, t.get(k), depth));
            else if (d == 4) t.remove(k);
        }
        return t;
    }

    /** Путь к NaN или бесконечности в теге или null. */
    private static String badNumber(Tag t, String path) {
        if (t instanceof DoubleTag || t instanceof FloatTag) return Double.isFinite(((NumericTag) t).getAsDouble()) ? null : path + " = " + t;
        if (t instanceof CompoundTag c) {
            for (String k : c.getAllKeys()) {
                String s = badNumber(c.get(k), path + "." + k);
                if (s != null) return s;
            }
        }
        if (t instanceof ListTag l) {
            for (int i = 0; i < l.size(); i++) {
                String s = badNumber(l.get(i), path + "[" + i + "]");
                if (s != null) return s;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------- площадка

    private static boolean ours(Block b) {
        return BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(FcsMod.MODID);
    }

    /** Блоки мода, которые ставятся сами по себе (передатчики - на гранях остальных, пластина - только с подшипником). */
    private static List<Block> standalone() {
        List<Block> out = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (ours(b) && b != FcsRegistry.RADAR_LINK.get() && b != FcsRegistry.GUN_LINK.get()
                    && !BuiltInRegistries.BLOCK.getKey(b).getPath().contains("plate")) out.add(b);
        }
        return out;
    }

    /** Все блоки мода по одному на сетке (шаг 5), сверху у каждого - радарный передатчик одной из сетей, сбоку иногда орудийный. */
    private static List<BlockPos> zoo(GameTestHelper h, List<UUID> nets, Random r) {
        List<BlockPos> out = new ArrayList<>();
        List<Block> all = standalone();
        for (int i = 0; i < all.size(); i++) {
            BlockPos p = new BlockPos(6 + 5 * (i % 8), 2, 8 + 5 * (i / 8));
            h.setBlock(p, all.get(i).defaultBlockState());
            FcsGameTests.CREATED.add(h.absolutePos(p));
            out.add(h.absolutePos(p));
            String name = BuiltInRegistries.BLOCK.getKey(all.get(i)).getPath();
            boolean core = name.contains("camera") || name.contains("monitor") || name.equals("fire_control_computer");
            FcsGameTests.placeLink(h, p, Direction.UP, nets.get(core ? 0 : r.nextInt(nets.size())));
            if (h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof KineticBlockEntity
                    && all.get(i).defaultBlockState().hasProperty(BlockStateProperties.FACING)) {
                Direction back = all.get(i).defaultBlockState().getValue(BlockStateProperties.FACING).getOpposite();
                if (h.getBlockState(p.relative(back)).isAir()) FcsGameTests.motor(h, p.relative(back), back.getOpposite(), 64);
            }
            out.add(h.absolutePos(p.above()));
            if (i % 3 == 0) out.add(h.absolutePos(gunLink(h, p, nets.get(r.nextInt(nets.size())))));
        }
        return out;
    }

    private static BlockPos gunLink(GameTestHelper h, BlockPos on, UUID gun) {
        BlockPos at = on.relative(Direction.WEST);
        h.setBlock(at, FcsRegistry.GUN_LINK.get().defaultBlockState().setValue(dev.radarfcs.block.GunLinkBlock.FACING, Direction.WEST));
        FcsGameTests.CREATED.add(h.absolutePos(at));
        if (h.getLevel().getBlockEntity(h.absolutePos(at)) instanceof dev.radarfcs.block.GunLinkBlockEntity be) be.setNetwork(gun);
        return at;
    }

    /** Блоки мода с данными на площадке теста. */
    private static List<BlockEntity> entities(GameTestHelper h) {
        AABB box = h.getBounds();
        ServerLevel l = h.getLevel();
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = (int) Math.floor(box.minX) >> 4; cx <= (int) Math.floor(box.maxX) >> 4; cx++) {
            for (int cz = (int) Math.floor(box.minZ) >> 4; cz <= (int) Math.floor(box.maxZ) >> 4; cz++) {
                var chunk = l.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var be : List.copyOf(chunk.getBlockEntities().values())) {
                    if (ours(be.getBlockState().getBlock()) && box.contains(Vec3.atCenterOf(be.getBlockPos()))) out.add(be);
                }
            }
        }
        out.sort(java.util.Comparator.comparingLong(be -> be.getBlockPos().asLong()));
        return out;
    }

    /** Сохранение и тег клиента каждого блока: без NaN, не больше предела, читаются обратно. */
    private static void checkSaves(GameTestHelper h, String when) {
        var reg = h.getLevel().registryAccess();
        for (BlockEntity be : entities(h)) {
            String who = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
            CompoundTag save = be.saveWithFullMetadata(reg), sync = be.getUpdateTag(reg);
            String bad = badNumber(save, who);
            if (bad == null) bad = badNumber(sync, who + " (sync)");
            if (bad != null) throw new GameTestAssertException(when + ": not a number in saved data: " + bad);
            if (save.sizeInBytes() > 262144 || sync.sizeInBytes() > 262144) {
                throw new GameTestAssertException(when + ": " + who + " data is too big: save " + save.sizeInBytes() + ", sync " + sync.sizeInBytes());
            }
            if (BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), save, reg) == null) {
                throw new GameTestAssertException(when + ": " + who + " does not load its own save");
            }
        }
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerLevel l = h.getLevel();
        FakePlayer p = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        p.setGameMode(GameType.CREATIVE);
        Vec3 c = h.absoluteVec(new Vec3(20, 3, 20));
        p.moveTo(c.x, c.y, c.z, 0, 0);
        l.addNewPlayer(p);                                                    // просмотр дальней камеры двигает чанки игрока
        PLAYERS.add(p);
        return p;
    }

    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();

    private static void end(ServerLevel l) {
        for (ServerPlayer p : PLAYERS) {
            dev.radarfcs.link.CameraViews.end(p);
            l.removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        PLAYERS.clear();
        FcsGameTests.cleanup(l);
    }

    // ------------------------------------------------------------------- пакеты

    /** Пакет обрабатывается сразу, в этом же потоке. */
    private record Direct(ServerPlayer player) implements IPayloadContext {
        @Override public ICommonPacketListener listener() { return player.connection; }
        @Override public CompletableFuture<Void> enqueueWork(Runnable task) {
            task.run();
            return CompletableFuture.completedFuture(null);
        }
        @Override public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) { return CompletableFuture.completedFuture(task.get()); }
        @Override public PacketFlow flow() { return PacketFlow.SERVERBOUND; }
        @Override public void handle(CustomPacketPayload payload) { }
        @Override public void finishCurrentTask(ConfigurationTask.Type type) { }
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, PayloadRegistration<CustomPacketPayload>> serverbound() {
        try {
            Field f = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            f.setAccessible(true);
            var all = ((Map<ConnectionProtocol, Map<ResourceLocation, PayloadRegistration<CustomPacketPayload>>>) f.get(null)).get(ConnectionProtocol.PLAY);
            Map<ResourceLocation, PayloadRegistration<CustomPacketPayload>> out = new HashMap<>();
            all.forEach((id, p) -> {
                if (id.getNamespace().equals(FcsMod.MODID) && p.matchesFlow(PacketFlow.SERVERBOUND)) out.put(id, p);
            });
            return out;
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("payload registry: " + e);
        }
    }

    private static ResourceLocation id(Class<? extends CustomPacketPayload> c) {
        try {
            return ((CustomPacketPayload.Type<?>) c.getField("TYPE").get(null)).id();
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException(c + ": " + e);
        }
    }

    /** Настройки, которые клиент послал бы для этого блока, - основа для порчи. */
    private static CompoundTag settings(Class<?> packet, BlockEntity be) {
        if (packet == FcsSettingsPayload.class) {
            CompoundTag t = SettingsNbt.write(new EngageSettings());
            t.putInt(FcsSettingsPayload.PRIORITY_KEY, 1);
            return t;
        }
        if (packet == GunPayloads.Save.class) return GunSettings.DEFAULT.write();
        if (packet == TransponderPayloads.Save.class && be instanceof IffTransponderBlockEntity i) return i.settings().write();
        if (packet == AutopilotPayloads.Save.class && be instanceof AutopilotBlockEntity a) return a.writeSettings();
        if (packet == DockingPayloads.Save.class && be instanceof DockingControllerBlockEntity d) return d.writeSettings();
        return new CompoundTag();
    }

    /** Блок, которому этот пакет предназначен (иначе обработчик сразу его отбросит). */
    private static boolean suits(Class<?> packet, String block) {
        return switch (packet.getSimpleName() + "/" + packet.getName().replaceAll(".*\\.|\\$.*", "")) {
            case "FcsSettingsPayload/FcsSettingsPayload", "FcsCommandPayload/FcsCommandPayload" -> block.equals("fire_control_computer");
            case "MonitorCommandPayload/MonitorCommandPayload" -> block.equals("radar_monitor");
            case "Save/GunPayloads" -> block.equals("gun_link");
            case "Save/BeaconPayloads" -> block.contains("beacon");
            case "Save/AutopilotPayloads" -> block.contains("bridge") || block.contains("autopilot");
            case "Save/TransponderPayloads" -> block.equals("iff_transponder");
            case "Save/DockingPayloads" -> block.contains("dock");
            case "SaveHeat/RocketNosePayloads", "SaveNet/RocketNosePayloads" -> block.contains("nose");
            default -> block.contains("camera");
        };
    }

    /** Случайный пакет: обычно своему блоку от игрока рядом. Возвращает описание. */
    private static String randomPacket(GameTestHelper h, Random r, ServerPlayer p, List<BlockPos> known,
                                       Map<ResourceLocation, PayloadRegistration<CustomPacketPayload>> reg, Map<String, Integer> sent) {
        ServerLevel l = h.getLevel();
        Class<? extends CustomPacketPayload> c = PACKETS.get(r.nextInt(PACKETS.size()));
        List<BlockPos> suited = new ArrayList<>();
        for (BlockPos q : known) if (suits(c, BuiltInRegistries.BLOCK.getKey(l.getBlockState(q).getBlock()).getPath())) suited.add(q);
        List<BlockPos> monitors = new ArrayList<>();
        for (BlockPos q : known) if (l.getBlockState(q).is(FcsRegistry.CAMERA_MONITOR.get())) monitors.add(q);
        RecordComponent[] rc = c.getRecordComponents();
        Object[] args = new Object[rc.length];
        Class<?>[] types = new Class<?>[rc.length];
        BlockPos at = null;
        for (int i = 0; i < rc.length; i++) {
            Class<?> t = types[i] = rc[i].getType();
            if (t == BlockPos.class) {
                List<BlockPos> from = rc[i].getName().equals("monitor") ? monitors : suited;
                BlockPos q = r.nextInt(12) == 0 || from.isEmpty()
                        ? r.nextBoolean() ? known.get(r.nextInt(known.size())) : new BlockPos(anyInt(r), anyInt(r), anyInt(r))
                        : from.get(r.nextInt(from.size()));
                args[i] = q;
                if (at == null || rc[i].getName().equals("monitor")) at = q;
            } else if (t == int.class) args[i] = anyInt(r);
            else if (t == long.class) args[i] = r.nextLong();
            else if (t == float.class) args[i] = (float) anyDouble(r);
            else if (t == double.class) args[i] = anyDouble(r);
            else if (t == boolean.class) args[i] = r.nextBoolean();
            else if (t == String.class) args[i] = r.nextInt(3) == 0 ? anyInt(r) + ";" + anyInt(r) + ";" + anyInt(r) + ";" + anyString(r) : anyString(r);
            else if (t == CompoundTag.class) args[i] = mutate(settings(c, at == null ? null : l.getBlockEntity(at)), r, 0);
            else if (t == List.class) {
                List<Long> keys = new ArrayList<>();
                for (int k = r.nextInt(8) == 0 ? 300 : r.nextInt(6); k > 0; k--) {
                    keys.add(r.nextBoolean() ? known.get(r.nextInt(known.size())).asLong() : r.nextLong());
                }
                args[i] = keys;
            } else throw new GameTestAssertException("no random value for " + t + " in " + c);
        }
        String what = c.getName().replaceAll(".*\\.", "") + Arrays.toString(args);
        PayloadRegistration<CustomPacketPayload> pr = reg.get(id(c));
        if (pr == null) return what;                                          // пакет аддона, которого нет
        CustomPacketPayload packet;
        try {
            packet = c.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException(what + ": " + e);
        }
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), l.registryAccess(), ConnectionType.NEOFORGE);
        try {
            pr.codec().encode(buf, packet);
        } catch (RuntimeException e) {
            return what;                                                      // такой пакет клиент и сам не отправит
        }
        packet = pr.codec().decode(buf);
        // управление камерой и её лазер сервер принимает только от игрока у монитора камер
        if (!monitors.isEmpty() && (c == CameraPayloads.Control.class || c == CameraPayloads.Designate.class)) at = monitors.get(0);
        if (c == DesignatorPayloads.Fire.class || c == DesignatorPayloads.Exclude.class) {
            p.moveTo(p.getX(), p.getY(), p.getZ(), r.nextFloat() * 360, r.nextFloat() * 40 - 20);
            p.startUsingItem(InteractionHand.MAIN_HAND);
        } else if (at != null && r.nextInt(15) != 0) p.moveTo(at.getX() + 0.5 + r.nextInt(5) - 2, at.getY(), at.getZ() + 0.5 + r.nextInt(5) - 2, r.nextFloat() * 360, 0);
        else p.moveTo(h.absolutePos(BlockPos.ZERO).getX() + 300, p.getY(), p.getZ());
        try {
            pr.handler().handle(packet, new Direct(p));
        } catch (RuntimeException | LinkageError e) {
            FcsMod.LOG.error("[radar_fcs test] fuzz: {}", what, e);
            throw new GameTestAssertException("handler failed on " + what + ": " + e);
        }
        sent.merge(c.getName().replaceAll(".*\\.", ""), 1, Integer::sum);
        return what;
    }

    /**
     * Мусорные пакеты всем блокам мода: 30 в тик, 300 тиков. Ничего не падает, в сохранениях нет NaN и разросшихся списков.
     * Потом вычислителю возвращают обычные настройки - он снова наводит и стреляет.
     */
    @GameTest(template = ARENA, batch = "fuzz_packets", timeoutTicks = 1000)
    public static void stressRandomPackets(GameTestHelper h) {
        packets(h, 1);
    }

    static void packets(GameTestHelper h, long seed) {
        FcsGameTests.floor(h);
        Random r = new Random(seed);
        var reg = serverbound();
        Set<ResourceLocation> listed = new HashSet<>();
        for (var c : PACKETS) listed.add(id(c));
        for (ResourceLocation id : reg.keySet()) if (!listed.contains(id)) throw new GameTestAssertException("packet is not in the fuzz test: " + id);
        List<UUID> nets = List.of(new UUID(seed, 1), new UUID(seed, 2));
        List<BlockPos> known = zoo(h, nets, r);
        BlockPos mount = new BlockPos(12, 1, 50), fcsPos = new BlockPos(6, 1, 50);
        FcsGameTests.autocannon(h, mount, Direction.EAST, 3, 256);
        FireControlBlockEntity fcs = FcsGameTests.fcsBare(h, fcsPos);
        FcsGameTests.placeLink(h, fcsPos, Direction.UP, nets.get(0));
        FcsGameTests.linkMount(h, mount, fcsPos);
        known.add(h.absolutePos(mount));
        known.add(h.absolutePos(fcsPos));
        ServerPlayer p = player(h, "fuzz_packets");
        Map<String, Integer> sent = new TreeMap<>();
        int[] fire = {0};
        // целеуказатель в руке игрока привязан к радарному монитору площадки
        ServerLevel level = h.getLevel();
        ItemStack laser = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FcsMod.MODID, "laser_designator")));
        for (BlockPos q : known) {
            if (!level.getBlockState(q).is(FcsRegistry.RADAR_MONITOR.get())) continue;
            p.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 2.5);
            p.setItemInHand(InteractionHand.MAIN_HAND, laser);
            p.gameMode.useItemOn(p, level, laser, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(q), Direction.SOUTH, q, false));
        }
        Set<String> reached = new java.util.TreeSet<>();
        // ходячий: стоящих мобов настройки по умолчанию не берут; один на весь тест - новые задачи теста заводятся до тиков
        SettingsGameTests.tough(FcsGameTests.movingTarget(h, EntityType.HUSK, new Vec3(30.5, 1, 44.5), 0.1, 8)).setInvulnerable(true);
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t < 5) return;
            if (t <= 305) {
                for (int i = 0; i < 30; i++) {
                    randomPacket(h, r, p, known, reg, sent);
                    for (BlockPos q : known) {
                        BlockEntity be = level.getBlockEntity(q);
                        if (be instanceof dev.radarfcs.block.CameraBlockEntity cam) {
                            if (cam.controller(level.getGameTime()) != null) reached.add(cam.designator() ? "laser camera viewed" : "camera viewed");
                            if (!cam.name().isEmpty()) reached.add("camera renamed");
                            if (!cam.guns().isEmpty()) reached.add("camera guns");
                        } else if (be instanceof FireControlBlockEntity f && !SettingsNbt.write(f.settings()).equals(SettingsNbt.write(new EngageSettings()))) {
                            reached.add("computer settings");
                        }
                    }
                }
                if (t % 15 == 0) checkSaves(h, "t " + t);
                return;
            }
            if (t == 306) {
                FcsMod.LOG.info("[radar_fcs test] fuzz packets: {}, reached {}", sent, reached);
                if (reached.size() < 5) throw new GameTestAssertException("packets did not get through the checks: only " + reached);
                p.stopUsingItem();
                for (var c : PACKETS) {
                    if (reg.containsKey(id(c)) && !sent.containsKey(c.getName().replaceAll(".*\\.", ""))) {
                        throw new GameTestAssertException("no " + c + " reached its handler");
                    }
                }
                // остаются вычислитель, станок и их передатчики
                Set<BlockPos> keep = new HashSet<>();
                for (BlockPos q : List.of(mount, fcsPos)) {
                    keep.add(h.absolutePos(q));
                    for (Direction d : Direction.values()) keep.add(h.absolutePos(q.relative(d)));
                }
                for (BlockEntity be : entities(h)) {
                    if (!keep.contains(be.getBlockPos())) h.getLevel().setBlock(be.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
                }
                fcs.applySettings(new EngageSettings(), null);
                fcs.assembleAll(null);
            }
            MountState m = fcs.mountStates().isEmpty() ? null : fcs.mountStates().get(0);
            if (m != null && m.status == Status.FIRE && ++fire[0] >= 10) {
                h.succeed();
                return;
            }
            if (t == 900) throw new GameTestAssertException("the computer does not fire after the fuzz: " + (m == null ? "no mount" : m.status + " " + m.note));
        });
    }

    // ------------------------------------------------------------------- NBT

    /**
     * Испорченный NBT (схематика, правка мира, старая версия): каждый тик двум блокам мода подставляются данные, в которых
     * треть значений - мусор (кроме кинетики самого Create). С Aeronautics - и собранным подшипникам орудия с их
     * пластинами, пока кольца крутятся. Блоки работают дальше, ничего не падает, NaN не остаётся в сохранениях.
     */
    @GameTest(template = ARENA, batch = "fuzz_nbt", timeoutTicks = 600)
    public static void stressBrokenNbt(GameTestHelper h) {
        nbt(h, 1);
    }

    static void nbt(GameTestHelper h, long seed) {
        FcsGameTests.floor(h);
        Random r = new Random(seed);
        List<UUID> nets = List.of(new UUID(seed, 1), new UUID(seed, 2));
        zoo(h, nets, r);
        ServerLevel level = h.getLevel();
        Map<String, Integer> done = new TreeMap<>();
        var access = level.registryAccess();
        // подшипники орудия с поворотной частью, кольца крутит мотор через шестерню
        List<BlockPos> bearings = new ArrayList<>();
        Set<UUID> subs = new HashSet<>();
        boolean sim = dev.radarfcs.compat.Mods.SIMULATED;
        if (sim) {
            subs.addAll(SableTestSupport.allSubs(level));
            for (int i = 0; i < 3; i++) {
                BlockPos b = new BlockPos(10 + 14 * i, 2, 48);
                h.setBlock(b, dev.radarfcs.block.GunBearings.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
                h.setBlock(b.above(), FcsGameTests.block("create:andesite_casing").defaultBlockState());
                h.setBlock(b.east(), FcsGameTests.block("create:cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
                FcsGameTests.motor(h, b.east().below(), Direction.UP, 32);
                bearings.add(h.absolutePos(b));
            }
        }
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (sim) for (UUID id : SableTestSupport.allSubs(level)) if (subs.add(id)) SableTestSupport.trackId(level, id);
            if (sim && t % 40 == 5) {                                         // испорченные разобрались - собрать снова
                for (BlockPos b : bearings) {
                    if (!(level.getBlockEntity(b) instanceof dev.radarfcs.block.GunBearingBlockEntity g) || g.assembled()) continue;
                    if (level.getBlockState(b.above()).isAir()) level.setBlock(b.above(), FcsGameTests.block("create:andesite_casing").defaultBlockState(), 3);
                    g.assembleNow();
                    done.merge("(assembled)", 1, Integer::sum);
                }
            }
            if (t < 25) return;                                               // блоки успели поработать: в тегах есть всё
            if (t <= 425) {
                List<BlockEntity> all = entities(h);
                List<BlockEntity> turning = new ArrayList<>();
                for (BlockPos b : bearings) {
                    if (!(level.getBlockEntity(b) instanceof dev.radarfcs.block.GunBearingBlockEntity g)) continue;
                    turning.add(g);
                    if (g.platePos() != null && level.isLoaded(g.platePos()) && level.getBlockEntity(g.platePos()) instanceof KineticBlockEntity plate
                            && ours(plate.getBlockState().getBlock())) turning.add(plate);
                }
                for (int i = 0; i < 2; i++) {
                    BlockEntity be = i == 1 && t % 8 == 0 && !turning.isEmpty() ? turning.get(r.nextInt(turning.size())) : all.get(r.nextInt(all.size()));
                    String who = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
                    CompoundTag tag = mutate(be.saveWithoutMetadata(access), r, 0);
                    try {
                        be.loadWithComponents(tag, access);
                        be.setChanged();
                    } catch (RuntimeException e) {
                        FcsMod.LOG.error("[radar_fcs test] fuzz nbt: {} {}", who, tag, e);
                        throw new GameTestAssertException(who + " does not load " + tag + ": " + e);
                    }
                    done.merge(who, 1, Integer::sum);
                }
                if (t % 10 == 0) checkSaves(h, "t " + t);
                return;
            }
            if (t == 470) {
                checkSaves(h, "t " + t);
                FcsMod.LOG.info("[radar_fcs test] fuzz nbt: {}", done);
                h.succeed();
            }
        });
    }

    // ------------------------------------------------------------------- клики

    /**
     * Случайные клики: всеми предметами мода, ключом и пустой рукой, с Shift и без, по всем блокам мода и их граням;
     * блоки ломаются, рядом появляется и пропадает красный камень. Ничего не падает; когда всё убрано, в сетях, списке
     * камер и транспондерах ничего не остаётся.
     */
    @GameTest(template = ARENA, batch = "fuzz_clicks", timeoutTicks = 700)
    public static void stressRandomClicks(GameTestHelper h) {
        clicks(h, 1);
    }

    static void clicks(GameTestHelper h, long seed) {
        FcsGameTests.floor(h);
        Random r = new Random(seed);
        List<UUID> nets = List.of(new UUID(seed, 1), new UUID(seed, 2));
        ServerLevel l = h.getLevel();
        List<ItemStack> items = new ArrayList<>();
        for (Item it : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(it).getNamespace().equals(FcsMod.MODID)) items.add(new ItemStack(it));
        }
        for (int i = items.size() / 3; i >= 0; i--) {
            items.add(ItemStack.EMPTY);
            items.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wrench"))));
        }
        ServerPlayer p = player(h, "fuzz_clicks");
        boolean sable = dev.radarfcs.compat.Mods.SABLE;
        Set<UUID> subs = new HashSet<>();
        if (sable) subs.addAll(SableTestSupport.allSubs(l));
        int[] clicks = {0};
        List<BlockPos> known = new ArrayList<>();
        BlockPos lo = new BlockPos(3, 1, 5), hi = new BlockPos(46, 8, 34);
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (sable) for (UUID id : SableTestSupport.allSubs(l)) if (subs.add(id)) SableTestSupport.trackId(l, id);
            if (t < 5) return;
            if (t <= 365) {
                if (t % 60 == 5) {
                    clear(h, lo, hi);
                    known.clear();
                    known.addAll(zoo(h, nets, r));
                }
                for (int i = 0; i < 12; i++) {
                    BlockPos at = known.get(r.nextInt(known.size()));
                    Direction face = Direction.values()[r.nextInt(6)];
                    if (r.nextInt(4) == 0) at = at.relative(Direction.values()[r.nextInt(6)]);
                    ItemStack stack = items.get(r.nextInt(items.size())).copy();
                    String what = stack + (p.isShiftKeyDown() ? " (shift)" : "") + " at " + l.getBlockState(at) + " " + face;
                    try {
                        switch (r.nextInt(16)) {
                            case 0 -> l.destroyBlock(at, false);
                            case 1 -> l.setBlock(at.relative(face), (r.nextBoolean() ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState(), 3);
                            case 2 -> {
                                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                                p.gameMode.useItem(p, l, stack, InteractionHand.MAIN_HAND);
                                if (r.nextBoolean()) p.releaseUsingItem();
                            }
                            default -> {
                                p.setShiftKeyDown(r.nextInt(3) == 0);
                                p.moveTo(at.getX() + 0.5 + face.getStepX() * 2, at.getY() + face.getStepY(), at.getZ() + 0.5 + face.getStepZ() * 2,
                                        r.nextFloat() * 360, r.nextFloat() * 180 - 90);
                                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                                Vec3 hit = Vec3.atCenterOf(at).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
                                p.gameMode.useItemOn(p, l, stack, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, at, false));
                                clicks[0]++;
                            }
                        }
                    } catch (RuntimeException | LinkageError e) {
                        FcsMod.LOG.error("[radar_fcs test] fuzz click: {}", what, e);
                        throw new GameTestAssertException("t " + t + ": click failed: " + what + ": " + e);
                    }
                }
                if (t % 20 == 0) checkSaves(h, "t " + t);
                return;
            }
            if (t == 370) clear(h, lo, hi);
            if (t == 420) {
                List<String> left = new ArrayList<>();
                for (BlockEntity be : entities(h)) left.add("block " + be.getBlockState() + " at " + be.getBlockPos());
                for (UUID n : nets) if (LinkRegistry.usage(l, n)[0] > 0) left.add("links of " + n + ": " + LinkRegistry.usage(l, n)[0]);
                AABB box = h.getBounds();
                dev.radarfcs.link.CameraIndex.get(l).all().keySet().forEach(q -> {
                    if (box.contains(Vec3.atCenterOf(q))) left.add("camera at " + q);
                });
                dev.radarfcs.iff.IffRegistry.infos(l).forEach(i -> {
                    if (i.toString().contains("fuzz")) left.add("transponder " + i);
                });
                if (!left.isEmpty()) throw new GameTestAssertException("left after everything was removed: " + left);
                FcsMod.LOG.info("[radar_fcs test] fuzz clicks: {}", clicks[0]);
                h.succeed();
            }
        });
    }

    private static void clear(GameTestHelper h, BlockPos lo, BlockPos hi) {
        for (BlockPos q : BlockPos.betweenClosed(lo, hi)) {
            if (!h.getBlockState(q).isAir()) h.setBlock(q, Blocks.AIR.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------- мосты сети

    /**
     * Шесть единиц аппаратуры, восемь мостов, семь сетей: 25 раз по шесть случайных действий (поставить, снять или
     * отключить передатчик, сломать или вернуть мост). Реестр сетей после каждого раза совпадает с моделью, посчитанной
     * по блокам в мире: кто с кем связан и в каких сетях.
     */
    @GameTest(template = ARENA, batch = "fuzz_bridges", timeoutTicks = 900)
    public static void stressBridgesMatchModel(GameTestHelper h) {
        bridges(h, 1);
    }

    static void bridges(GameTestHelper h, long seed) {
        FcsGameTests.floor(h);
        Random r = new Random(seed);
        ServerLevel l = h.getLevel();
        List<UUID> nets = new ArrayList<>();
        for (int i = 0; i < 7; i++) nets.add(new UUID(seed, 100 + i));
        List<BlockPos> gear = new ArrayList<>(), hubs = new ArrayList<>(), all = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            BlockPos q = new BlockPos(8 + 6 * (i % 5), 4, 8 + 6 * (i / 5));
            (i < 6 ? gear : hubs).add(q);
            all.add(q);
            h.setBlock(q, (i < 6 ? FcsRegistry.CAMERA_MONITOR : FcsRegistry.NETWORK_BRIDGE).get().defaultBlockState());
            FcsGameTests.CREATED.add(h.absolutePos(q));
        }
        int[] round = {0}, seen = {0};
        h.onEachTick(() -> {
            int t = (int) h.getTick();
            if (t < 5) return;
            if (t % 30 == 5) {
                for (int i = 0; i < 6; i++) {
                    BlockPos q = all.get(r.nextInt(all.size()));
                    Direction d = Direction.values()[r.nextInt(6)];
                    BlockPos at = q.relative(d), beyond = at.relative(d);
                    UUID net = nets.get(r.nextInt(nets.size()));
                    switch (r.nextInt(8)) {
                        case 0 -> h.setBlock(at, Blocks.AIR.defaultBlockState());
                        case 1 -> {
                            if (!h.getBlockState(at).isAir()) h.setBlock(beyond, Blocks.REDSTONE_BLOCK.defaultBlockState());
                        }
                        case 2 -> h.setBlock(beyond, Blocks.AIR.defaultBlockState());
                        case 3 -> {
                            if (hubs.contains(q)) h.setBlock(q, (h.getBlockState(q).isAir() ? FcsRegistry.NETWORK_BRIDGE.get() : Blocks.AIR).defaultBlockState());
                        }
                        default -> {
                            if (!h.getBlockState(q).isAir() && LinkRegistry.usage(l, net)[0] < LinkRegistry.BASE_LINKS) FcsGameTests.placeLink(h, q, d, net);
                        }
                    }
                }
            }
            if (t % 30 != 4) return;
            // модель: передатчики, которые стоят в мире и не отключены сигналом
            Map<BlockPos, Set<UUID>> direct = new HashMap<>();
            for (BlockPos q : all) {
                for (Direction d : Direction.values()) {
                    BlockPos at = h.absolutePos(q.relative(d));
                    if (!(l.getBlockEntity(at) instanceof RadarLinkBlockEntity be) || be.network() == null) continue;
                    if (RadarLinkBlock.controlSignal(l, at, l.getBlockState(at)) >= 15) continue;
                    direct.computeIfAbsent(be.attached(), k -> new HashSet<>()).add(be.network());
                }
            }
            Map<UUID, Set<UUID>> joined = new HashMap<>();
            for (UUID n : nets) joined.put(n, new HashSet<>(Set.of(n)));
            for (BlockPos q : hubs) {
                if (h.getBlockState(q).isAir()) continue;
                Set<UUID> on = direct.getOrDefault(h.absolutePos(q), Set.of()), merged = new HashSet<>();
                for (UUID n : on) merged.addAll(joined.get(n));
                for (UUID n : merged) joined.put(n, merged);
            }
            Map<BlockPos, Set<UUID>> model = new HashMap<>();
            for (BlockPos q : gear) {
                Set<UUID> s = new HashSet<>();
                for (UUID n : direct.getOrDefault(h.absolutePos(q), Set.of())) s.addAll(joined.get(n));
                model.put(h.absolutePos(q), s);
            }
            for (BlockPos a : model.keySet()) {
                Set<UUID> real = LinkRegistry.networksOf(l, a);
                if (!real.equals(model.get(a))) throw new GameTestAssertException("round " + round[0] + ": networks of " + a + ": " + real + ", expected " + model.get(a));
                for (BlockPos b : model.keySet()) {
                    if (a.equals(b)) continue;
                    boolean want = !java.util.Collections.disjoint(model.get(a), model.get(b));
                    if (want) seen[0]++;
                    if (LinkRegistry.linked(l, a, b) != want || LinkRegistry.linkedTo(l, a).contains(b) != want) {
                        throw new GameTestAssertException("round " + round[0] + ": " + a + " and " + b + " linked: " + !want + ", expected " + want);
                    }
                }
            }
            if (++round[0] >= 25) {
                FcsMod.LOG.info("[radar_fcs test] fuzz bridges: {} rounds, {} linked pairs", round[0], seen[0]);
                if (seen[0] < 50) throw new GameTestAssertException("too few links to check: " + seen[0]);
                h.succeed();
            }
        });
    }
}
