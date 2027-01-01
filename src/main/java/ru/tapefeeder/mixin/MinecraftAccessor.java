package ru.tapefeeder.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Gives access to vanilla's private Minecraft#startAttack() - the exact same
 * code path as a physical left mouse click (uses the crosshair hit result,
 * attack cooldown, item swing, sweep attack etc.). No camera movement involved.
 */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {

    @Invoker("startAttack")
    boolean tapefeeder$startAttack();
}
