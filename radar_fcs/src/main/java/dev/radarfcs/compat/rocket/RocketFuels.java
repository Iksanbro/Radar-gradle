package dev.radarfcs.compat.rocket;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Топливо жидкостных ракетных зарядов: сколько тиков тяги даёт полный заряд (1000 мБ). Пороховой заряд ракеты
 * CBC Enchanced Shells - 30 тиков (1.5 с). Чем сложнее получить топливо, тем оно сильнее: лава - минимум, топливо
 * Create: Diesel Generators - средне, Create: The Factory Must Grow и Create: Petrochem - от среднего до максимума
 * (сырая нефть слабее, переработанное и очищенное топливо сильнее). Топливо других модов - по общим тегам {@code c:}.
 * Неполный заряд - пропорционально количеству.
 */
public final class RocketFuels {
    public static final int CAPACITY = 1000;

    /** ID жидкости (источник; «flowing_» снимается) -> тиков тяги на 1000 мБ. */
    private static final Map<ResourceLocation, Integer> BY_ID = new LinkedHashMap<>();
    /** Общие теги жидкостей - для топлива модов не из таблицы (по порядку: первый подошедший). */
    private static final Map<TagKey<Fluid>, Integer> BY_TAG = new LinkedHashMap<>();

    static {
        put("minecraft", "lava", 20);
        // Create: Diesel Generators - средне
        put("createdieselgenerators", "crude_oil", 25);
        put("createdieselgenerators", "plant_oil", 25);
        put("createdieselgenerators", "ethanol", 35);
        put("createdieselgenerators", "biodiesel", 40);
        put("createdieselgenerators", "diesel", 45);
        put("createdieselgenerators", "gasoline", 45);
        // Create: The Factory Must Grow - от среднего до максимума
        put("tfmg", "crude_oil", 30);
        put("tfmg", "creosote", 30);
        put("tfmg", "heavy_oil", 35);
        put("tfmg", "naphtha", 50);
        put("tfmg", "diesel", 55);
        put("tfmg", "gasoline", 60);
        put("tfmg", "lpg", 60);
        put("tfmg", "butane", 60);
        put("tfmg", "propane", 60);
        put("tfmg", "hydrogen", 65);
        put("tfmg", "kerosene", 70);
        // Create: Petrochem - от среднего до максимума (очищенное и переработанное - сильнее)
        put("petrochem", "petroleum", 30);
        put("petrochem", "oil", 30);
        put("petrochem", "desalted_oil", 30);
        put("petrochem", "fuel_oil", 40);
        put("petrochem", "heavy_naphta", 45);
        put("petrochem", "heavy_diesel", 50);
        put("petrochem", "light_naphta", 50);
        put("petrochem", "desulfurized_heavy_naphta", 50);
        put("petrochem", "diesel", 55);
        put("petrochem", "light_diesel", 55);
        put("petrochem", "desulfurized_heavy_diesel", 55);
        put("petrochem", "gasoline", 60);
        put("petrochem", "lpg", 60);
        put("petrochem", "butane", 60);
        put("petrochem", "hydrocracked_gasoline", 65);
        put("petrochem", "hydrogen", 65);
        put("petrochem", "kerosene", 65);
        put("petrochem", "desulfurized_kerosene", 70);
        // топливо других модов по общим тегам - средние значения
        tag("kerosene", 60);
        tag("lpg", 50);
        tag("gasoline", 45);
        tag("diesel", 45);
        tag("biodiesel", 40);
        tag("ethanol", 35);
        tag("fuel", 40);
        tag("crude_oil", 25);
    }

    private RocketFuels() {}

    private static void put(String ns, String path, int ticks) {
        BY_ID.put(ResourceLocation.fromNamespaceAndPath(ns, path), ticks);
    }

    private static void tag(String path, int ticks) {
        BY_TAG.put(TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", path)), ticks);
    }

    /** Тиков тяги полного заряда этой жидкостью; 0 - не топливо. */
    public static int ticksPerCharge(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return 0;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        String path = id.getPath().startsWith("flowing_") ? id.getPath().substring("flowing_".length()) : id.getPath();
        Integer t = BY_ID.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path));
        if (t != null) return t;
        if (fluid.isSame(Fluids.LAVA)) return BY_ID.get(ResourceLocation.withDefaultNamespace("lava"));
        var state = fluid.defaultFluidState();
        for (var e : BY_TAG.entrySet()) if (state.is(e.getKey())) return e.getValue();
        return 0;
    }

    public static boolean accepts(FluidStack stack) {
        return !stack.isEmpty() && ticksPerCharge(stack.getFluid()) > 0;
    }

    /** Тиков тяги заряда с этим топливом (неполный - пропорционально). */
    public static int ticks(FluidStack stack) {
        if (stack.isEmpty()) return 0;
        return (int) Math.round(ticksPerCharge(stack.getFluid()) * Math.min(stack.getAmount(), CAPACITY) / (double) CAPACITY);
    }

    /** Таблица для подсказок и документации. */
    public static Map<ResourceLocation, Integer> table() {
        return java.util.Collections.unmodifiableMap(BY_ID);
    }
}
