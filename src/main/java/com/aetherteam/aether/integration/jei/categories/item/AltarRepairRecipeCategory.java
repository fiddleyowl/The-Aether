package com.aetherteam.aether.integration.jei.categories.item;

import com.aetherteam.aether.Aether;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.recipe.recipes.item.AltarRepairRecipe;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

public class AltarRepairRecipeCategory extends AbstractAetherCookingRecipeCategory<AltarRepairRecipe> implements IRecipeCategory<AltarRepairRecipe> {
    public static final Identifier UID = Identifier.fromNamespaceAndPath(Aether.MODID, "repairing");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Aether.MODID, "textures/gui/menu/altar.png");
    public static final IRecipeType<AltarRepairRecipe> RECIPE_TYPE = IRecipeType.create(Aether.MODID, "repairing", AltarRepairRecipe.class);

    public AltarRepairRecipeCategory(IGuiHelper guiHelper) {
        super("altar.repairing", UID,
            guiHelper.createDrawable(TEXTURE, 55, 16, 82, 54),
            guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(AetherBlocks.ALTAR.get())),
            guiHelper.drawableBuilder(FLAME_TEXTURE, 0, 0, 14, 14).setTextureSize(14, 14).build(),
            guiHelper.createAnimatedDrawable(guiHelper.drawableBuilder(ARROW_TEXTURE, 0, 0, 24, 16).setTextureSize(24, 16).build(), 100, IDrawableAnimated.StartDirection.LEFT, false),
            RECIPE_TYPE);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AltarRepairRecipe recipe, IFocusGroup focusGroup) {
        var input = builder.addInputSlot(1, 1);
        var output = builder.addOutputSlot(61, 19);
        var context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);
        for (ItemStack stack : recipe.input().display().resolveForStacks(context)) {
            ItemStack damaged = stack.copy();
            if (damaged.isDamageableItem() && !damaged.isDamaged()) {
                damaged.setDamageValue(damaged.getMaxDamage() * 3 / 4);
            }
            // Custom ingredients may require particular components, including exact damage.
            ItemStack example = recipe.input().test(damaged) ? damaged : stack;
            input.add(example);
            output.add(recipe.assemble(new SingleRecipeInput(example)));
        }
        // A tag can offer many tools. Focusing one must show that same tool on both sides.
        builder.createFocusLink(input, output);
    }

    @Override
    public void draw(AltarRepairRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        super.draw(recipe, recipeSlotsView, guiGraphics, mouseX, mouseY);
        this.animatedProgressArrow.draw(guiGraphics, 24, 18);
        this.fuelIndicator.draw(guiGraphics, 1, 20);
        this.drawExperience(recipe, guiGraphics, 1, this.background);
        this.drawCookingTime(guiGraphics, 45, recipe.cookingTime(), this.background);
    }
}
