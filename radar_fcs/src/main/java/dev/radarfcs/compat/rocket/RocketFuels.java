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
 * CBC Enchanced Shells - 30 тиков (1.5 с). Неготовое топливо (нефть, нафта, неочищенные фракции) - 0.5 с, лава - 1 с,
 * готовое топливо Create: Diesel Generators - 1.75-2.25 с, готовое топливо Create: The Factory Must Grow и
 * Create: Petrochem - 3-6.5 с (три полных заряда керосина - 19.5 с). Топливо других модов - по общим тегам {@code c:}.
 * Неполный заряд - пропорционально количеству.
 */
public final class RocketFuels {
    public static final int CAPACITY = 1000;
    /** Неготовое топливо (нефть, нафта, неочищенные фракции) - 0.5 с. */
    static final int RAW = 10;

    /** ID жидкости (источник; «flowing_» снимается) -> тиков тяги на 1000 мБ. */
    private static final Map<ResourceLocation, Integer> BY_ID = new LinkedHashMap<>();
    /** Общие теги жидкостей - для топлива модов не из таблицы (по порядку: первый подошедший). */
    private static final Map<TagKey<Fluid>, Integer> BY_TAG = new LinkedHashMap<>();

    static {
        put("minecraft", "lava", 20);
        // Create: Diesel Generators - готовое топливо средне; сырьё (нефть, растительное масло) - как неготовое
        put("createdieselgenerators", "crude_oil", RAW);
        put("createdieselgenerators", "plant_oil", RAW);
        put("createdieselgenerators", "ethanol", 35);
        put("createdieselgenerators", "biodiesel", 40);
        put("createdieselgenerators", "diesel", 45);
        put("createdieselgenerators", "gasoline", 45);
        // Create: The Factory Must Grow - сырьё и полупродукты слабые, готовое топливо - сильное (3 керосина - 19.5 с)
        put("tfmg", "crude_oil", RAW);
        put("tfmg", "heavy_oil", RAW);
        put("tfmg", "creosote", RAW);
        put("tfmg", "naphtha", RAW);
        put("tfmg", "diesel", 100);
        put("tfmg", "gasoline", 110);
        put("tfmg", "lpg", 110);
        put("tfmg", "butane", 110);
        put("tfmg", "propane", 110);
        put("tfmg", "hydrogen", 120);
        put("tfmg", "kerosene", 130);
        // Create: Petrochem - нефть, нафты и неочищенные фракции слабые, готовое (очищенное) топливо - сильное
        put("petrochem", "petroleum", RAW);
        put("petrochem", "oil", RAW);
        put("petrochem", "desalted_oil", RAW);
        put("petrochem", "heavy_naphta", RAW);
        put("petrochem", "light_naphta", RAW);
        put("petrochem", "desulfurized_heavy_naphta", RAW);
        put("petrochem", "heavy_diesel", RAW);
        put("petrochem", "light_diesel", RAW);
        put("petrochem", "kerosene", RAW);
        put("petrochem", "fuel_oil", 60);
        put("petrochem", "diesel", 100);
        put("petrochem", "desulfurized_heavy_diesel", 100);
        put("petrochem", "gasoline", 110);
        put("petrochem", "lpg", 110);
        put("petrochem", "butane", 110);
        put("petrochem", "hydrocracked_gasoline", 120);
        put("petrochem", "hydrogen", 120);
        put("petrochem", "desulfurized_kerosene", 130);
        // топливо других модов по общим тегам - средние значения, нефть - как неготовое
        tag("kerosene", 60);
        tag("lpg", 50);
        tag("gasoline", 45);
        tag("diesel", 45);
        tag("biodiesel", 40);
        tag("ethanol", 35);
        tag("fuel", 40);
        tag("crude_oil", RAW);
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
