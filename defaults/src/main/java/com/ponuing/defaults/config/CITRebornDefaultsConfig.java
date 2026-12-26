package com.ponuing.defaults.config;

import com.google.gson.Gson;
import com.google.gson.stream.JsonWriter;
import net.fabricmc.loader.api.FabricLoader;
import com.ponuing.CITReborn;

import java.io.*;

public class CITRebornDefaultsConfig {
    public float type_enchantment_scroll_multiplier = 1f;

    private static final File FILE = FabricLoader.getInstance().getConfigDir().resolve("citreborn-defaults.json").toFile();

    public static final CITRebornDefaultsConfig INSTANCE = read();

    public static CITRebornDefaultsConfig read() {
        if (!FILE.exists())
            return new CITRebornDefaultsConfig().write();

        try (Reader reader = new FileReader(FILE)) {
            CITRebornDefaultsConfig config = new Gson().fromJson(reader, CITRebornDefaultsConfig.class);
            if (config != null)
                return config;
        } catch (IOException | com.google.gson.JsonParseException e) {
            CITReborn.LOG.warn("Cannot read {}. Using defaults.", FILE, e);
        }
        return new CITRebornDefaultsConfig();
    }

    public CITRebornDefaultsConfig write() {
        Gson gson = new Gson();
        try (JsonWriter writer = gson.newJsonWriter(new FileWriter(FILE))) {
            writer.setIndent("    ");

            gson.toJson(gson.toJsonTree(this, CITRebornDefaultsConfig.class), writer);
        } catch (Exception e) {
            CITReborn.LOG.error("Could not save {}", FILE, e);
        }
        return this;
    }
}
