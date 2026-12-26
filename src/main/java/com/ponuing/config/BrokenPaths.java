package com.ponuing.config;

import com.ponuing.mixin.broken_paths.*;
import com.ponuing.pack.PackParser;
import net.minecraft.util.Identifier;
import net.minecraft.util.PathUtil;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * Optional support for legacy pack paths rejected by {@link Identifier}.
 * @see CITRebornConfig#broken_paths
 * @see CITRebornMixinConfiguration#broken_paths
 * @see ReloadableResourceManagerImplMixin
 * @see IdentifierMixin
 * @see DirectoryResourcePackMixin
 */
public class BrokenPaths {
    // Client reloads can overlap.
    private static volatile int clientReloads;
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    private static final Pattern FILE_NAME = Pattern.compile("[\\p{L}\\p{M}\\p{N} _+~@!$(),'.-]+");

    /** Return safe CIT path segments or an empty list. */
    public static List<String> legacyCitSegments(String path) {
        String[] parts = path.split("/", -1);
        if (parts.length < 3 || !PackParser.ROOTS.contains(parts[0]) || !parts[1].equals("cit"))
            return List.of();
        for (String part : parts)
            if (!FILE_NAME.matcher(part).matches() || part.endsWith(".") || part.endsWith(" "))
                return List.of();
        Path relative = Path.of(path);
        if (relative.isAbsolute() || !PathUtil.isNormal(relative) || !PathUtil.isAllowedName(relative))
            return List.of();
        return List.of(parts);
    }

    public static boolean processingBrokenPaths() {
        return clientReloads > 0;
    }

    public static synchronized void beginReload() {
        if (clientReloads++ == 0)
            WARNED.set(false);
    }

    public static boolean firstLegacyPath() {
        return WARNED.compareAndSet(false, true);
    }

    public static synchronized void endReload() {
        clientReloads--;
    }
}
