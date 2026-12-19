package com.inxups.inxvscore.client.guide;

import net.minecraft.I18n;
import net.minecraft.ItemStack;
import net.minecraft.TileEntityFurnace;

import java.util.List;

public final class SmeltingPreview {
    private SmeltingPreview() {}

    public static GuideRecipePreview of(ItemStack input, ItemStack output) {
        return new GuideRecipePreview(List.of(layout(input, output)));
    }

    public static GuideLayout layout(ItemStack input, ItemStack output) {
        int heat = TileEntityFurnace.getHeatLevelRequired(input.itemID);
        var b = GuideLayout.builder().title(I18n.getString("inxvscore.recipe.smelting"))
                .input(0, 0, input).flame(28, 0).arrow(52, 0).output(85, 0, output);
        if (heat > 0) b.note(I18n.getStringParams("inxvscore.recipe.heat", heat));
        return b.layout();
    }
}
