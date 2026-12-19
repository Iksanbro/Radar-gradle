package dev.radarfcs.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Совместимость с Wire Mod (печатная машинка): машинка отпускает управление, как только открыт любой экран
 * ({@code ConsoleClient.onClientTick}: {@code Minecraft.screen != null} - стоп). Список камер монитора камер - экран, и
 * при входе в камеру машинка отключалась. Наши экраны монитора камер (список и выбор орудий) для этой проверки не
 * считаются: машинка остаётся включённой и работает и через камеру. Клавиши на наших экранах машинка не перехватывает
 * (её собственная проверка {@code capturing()} по-прежнему видит экран). Без мода миксин не применяется (@Pseudo).
 */
@Pseudo
@Mixin(targets = "dev.wiremod.client.ConsoleClient")
public abstract class WireTypewriterMixin {
    @WrapOperation(method = "onClientTick", remap = false, require = 0,
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;",
                    remap = false))
    private static Screen radarFcs$keepTypingOnCameraScreens(Minecraft mc, Operation<Screen> original) {
        Screen s = original.call(mc);
        return s instanceof dev.radarfcs.client.CameraMonitorScreen || s instanceof dev.radarfcs.client.CameraGunsScreen ? null : s;
    }
}
