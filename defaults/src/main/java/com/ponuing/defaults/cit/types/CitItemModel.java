package com.ponuing.defaults.cit.types;

import net.minecraft.client.render.item.model.BasicItemModel;
import net.minecraft.client.render.item.model.ItemModel;
import net.minecraft.client.render.item.tint.TintSource;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.ModelSettings;

import java.util.List;

final class CitItemModel extends BasicItemModel {
    private final List<BakedQuad> quads;
    private final ModelSettings settings;
    private List<TintSource> lastTints;
    private ItemModel tinted;

    CitItemModel(List<BakedQuad> quads, ModelSettings settings) {
        super(List.of(), quads, settings);
        this.quads = quads;
        this.settings = settings;
    }

    ItemModel withTints(List<TintSource> tints) {
        if (tints.isEmpty())
            return this;
        if (lastTints != tints) {
            lastTints = tints;
            tinted = new BasicItemModel(tints, quads, settings);
        }
        return tinted;
    }
}
