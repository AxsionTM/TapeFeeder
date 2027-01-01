package ru.tapefeeder.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.tapefeeder.TapeFeeder;

/**
 * Adds the TapeFeeder menu keybind to Options.keyMappings before Options.load() reads
 * options.txt. That makes it a normal, rebindable key in Options -> Controls -> Key Binds
 * (category "TapeFeeder", default Right Shift) and its saved key persists across restarts.
 */
@Mixin(Options.class)
public abstract class OptionsMixin {

    @Shadow
    @Mutable
    public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void tapefeeder$addMenuKey(CallbackInfo ci) {
        KeyMapping menu = TapeFeeder.menuKey();
        if (menu == null) return;
        for (KeyMapping km : this.keyMappings) {
            if (km == menu) return;
        }
        KeyMapping[] extended = new KeyMapping[this.keyMappings.length + 1];
        System.arraycopy(this.keyMappings, 0, extended, 0, this.keyMappings.length);
        extended[extended.length - 1] = menu;
        this.keyMappings = extended;
    }
}
