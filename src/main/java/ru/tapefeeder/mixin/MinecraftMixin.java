package ru.tapefeeder.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.tapefeeder.TapeFeeder;

/**
 * Runs TapeFeeder logic at the end of every client tick.
 * End of tick is used so that eating (which can finish during entity ticking)
 * is detected before the next tick's vanilla key handling.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void tapefeeder$onClientTick(CallbackInfo ci) {
        TapeFeeder.onClientTick((Minecraft) (Object) this);
    }
}
