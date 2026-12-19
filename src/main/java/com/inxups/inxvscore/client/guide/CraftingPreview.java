package com.inxups.inxvscore.client.guide;

import net.minecraft.I18n;
import net.minecraft.IRecipe;
import net.minecraft.ShapedRecipes;
import net.minecraft.ShapelessRecipes;

import java.util.List;

/** Adapts registered MITE shaped and shapeless recipes without mutating their component stacks. */
public final class CraftingPreview {
    private CraftingPreview() {}

    public static GuideRecipePreview of(IRecipe recipe) { return of(List.of(recipe)); }

    public static GuideRecipePreview of(List<? extends IRecipe> recipes) {
        return new GuideRecipePreview(recipes.stream().map(CraftingPreview::layout).toList());
    }

    public static GuideLayout layout(IRecipe recipe) {
        int width;
        if (recipe instanceof ShapedRecipes shaped) width = shaped.recipeWidth;
        else if (recipe instanceof ShapelessRecipes) width = 3;
        else throw new IllegalArgumentException("Unsupported crafting recipe " + recipe.getClass());
        var inputs = recipe.getComponents();
        if (width < 1 || width > 3 || inputs.length > width * 3 || recipe.getRecipeOutput() == null)
            throw new IllegalArgumentException("Invalid crafting grid");
        String type = recipe instanceof ShapelessRecipes ? "shapeless" : "shaped";
        var b = GuideLayout.builder().title(I18n.getString("inxvscore.recipe." + type));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int i = row * width + col;
                int x = col * 19, y = row * 19;
                if (col < width && i < inputs.length && inputs[i] != null) b.input(x, y, inputs[i]);
                else b.empty(x, y);
            }
        }
        return b.arrow(66, 19).output(100, 19, recipe.getRecipeOutput()).layout();
    }
}
