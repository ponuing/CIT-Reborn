package com.ponuing.mixin.broken_paths;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.DataResult;
import com.ponuing.config.BrokenPaths;
import net.minecraft.resource.DirectoryResourcePack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.file.Path;
import java.util.List;

// Directory packs perform an extra filename check.
@Mixin(DirectoryResourcePack.class)
public class DirectoryResourcePackMixin {
    @ModifyExpressionValue(
            method = "open(Lnet/minecraft/util/Identifier;Ljava/nio/file/Path;)Lnet/minecraft/resource/InputSupplier;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/path/PathUtil;split(Ljava/lang/String;)Lcom/mojang/serialization/DataResult;"))
    private static DataResult<List<String>> CITReborn$legacyNames(DataResult<List<String>> original, Identifier id, Path root) {
        if (original.isSuccess())
            return original;
        // Equipment textures can load after reload.
        List<String> segments = BrokenPaths.legacyCitSegments(id.getPath());
        return segments.isEmpty() ? original : DataResult.success(segments);
    }
}
