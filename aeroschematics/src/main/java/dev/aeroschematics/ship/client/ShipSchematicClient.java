package dev.aeroschematics.ship.client;

import dev.aeroschematics.AeroRegistries;
import dev.aeroschematics.AeroSchematics;
import dev.aeroschematics.ship.ShipData;
import dev.aeroschematics.ship.ShipPlacement;
import dev.aeroschematics.ship.ShipSchematicItem;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of the ship schematic: the "filled" item model and an outline of where the ship will be built. */
public final class ShipSchematicClient {
    private static final Object PREVIEW_SLOT = new Object();

    private ShipSchematicClient() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> ItemProperties.register(AeroRegistries.SHIP_SCHEMATIC.get(),
                ResourceLocation.fromNamespaceAndPath(AeroSchematics.MOD_ID, "filled"),
                (stack, level, entity, seed) -> ShipSchematicItem.data(stack) != null ? 1 : 0)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        ShipData data = held(minecraft.player.getItemInHand(InteractionHand.MAIN_HAND));
        if (data == null) {
            data = held(minecraft.player.getItemInHand(InteractionHand.OFF_HAND));
        }
        if (data == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        AABB box = ShipPlacement.bounds(data.sizeX(), data.sizeY(), data.sizeZ(), ShipSchematicItem.target(minecraft.level, hit),
                ShipSchematicItem.rotation(data, minecraft.player.getDirection()));
        Outliner.getInstance().showAABB(PREVIEW_SLOT, box).colored(0x6886c5).lineWidth(1 / 16f);
    }

    private static ShipData held(ItemStack stack) {
        return stack.is(AeroRegistries.SHIP_SCHEMATIC.get()) ? ShipSchematicItem.data(stack) : null;
    }
}
