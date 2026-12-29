package com.blissroles.mixin;

import com.blissroles.BlissRoles;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides "joined the game" / "left the game" for role players. */
@Mixin(PlayerList.class)
public class JoinMessageMixin {
    @Inject(method = "broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V",
            at = @At("HEAD"), cancellable = true)
    private void blissroles$hide(Component message, boolean overlay, CallbackInfo ci) {
        if (message.getContents() instanceof TranslatableContents t
                && t.getKey().startsWith("multiplayer.player.")
                && t.getArgs().length > 0
                && t.getArgs()[0] instanceof Component name
                && BlissRoles.isRoleName(name.getString())) {
            ci.cancel();
        }
    }
}
