package com.ponuing.mixin.broken_paths;

import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.ponuing.CITReborn;
import com.ponuing.config.BrokenPaths;

import static com.ponuing.config.BrokenPaths.processingBrokenPaths;

@Mixin(Identifier.class)
public class IdentifierMixin {
    @Inject(method = "isPathValid", cancellable = true, at = @At("RETURN"))
    private static void CITReborn$allowLegacyPath(String path, CallbackInfoReturnable<Boolean> cir) {
        if (!processingBrokenPaths())
            return;

        if (!cir.getReturnValue()) {
            if (BrokenPaths.firstLegacyPath())
                CITReborn.logWarnLoading("Loading legacy resource paths with broken_paths enabled");

            cir.setReturnValue(true);
        }
    }
}
