package ru.tapefeeder.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.tapefeeder.TapeFeeder;

/**
 * Client-side /TapeFeeder commands. The command is handled locally and never
 * sent to the server (no server plugin / permissions needed).
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void tapefeeder$onSendCommand(String command, CallbackInfo ci) {
        if (TapeFeeder.handleClientCommand(command)) {
            ci.cancel();
        }
    }
}
