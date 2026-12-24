package com.aetherteam.aether.blockentity;

import com.aetherteam.aether.AetherTags;
import com.aetherteam.aether.mixin.mixins.common.accessor.AbstractFurnaceBlockEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * [CODE COPY] - {@link AbstractFurnaceBlockEntity}.<br><br>
 * Certain static methods are copied with minor noted changes, and use accessors for {@link AbstractFurnaceBlockEntity}.
 */
public abstract class AbstractAetherFurnaceBlockEntity extends AbstractFurnaceBlockEntity {
    private static final int[] SLOTS_FOR_UP = new int[]{0};
    private static final int[] SLOTS_FOR_DOWN = new int[]{2, 0};
    private static final int[] SLOTS_FOR_SIDES = new int[]{1};
    private ItemStack remainderItem = ItemStack.EMPTY;

    public AbstractAetherFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, RecipeType<? extends AbstractCookingRecipe> recipeType) {
        super(type, pos, state, recipeType);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbstractAetherFurnaceBlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        AbstractFurnaceBlockEntityAccessor timers = (AbstractFurnaceBlockEntityAccessor) blockEntity;
        boolean wasLit = timers.aether$getLitTimeRemaining() > 0;
        boolean changed = false;

        if (wasLit) {
            timers.aether$setLitTimeRemaining(timers.aether$getLitTimeRemaining() - 1);
        }

        ItemStack fuel = blockEntity.items.get(1);
        ItemStack ingredient = blockEntity.items.get(0);
        boolean hasInput = !ingredient.isEmpty();
        boolean hasFuel = !fuel.isEmpty();
        if (timers.aether$getLitTimeRemaining() > 0 || hasFuel && hasInput) {
            SingleRecipeInput input = new SingleRecipeInput(ingredient);
            var recipe = hasInput ? timers.aether$getQuickCheck().getRecipeFor(input, serverLevel).orElse(null) : null;
            ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.value().assemble(input);
            if (!result.isEmpty() && result.is(AetherTags.Items.SAVE_NBT_IN_RECIPE)) {
                result.applyComponents(ingredient.getComponentsPatch());
            }
            boolean canBurn = blockEntity.canBurn(result);
            if (timers.aether$getLitTimeRemaining() <= 0 && canBurn) {
                int duration = blockEntity.getBurnDuration(fuel);
                timers.aether$setLitTimeRemaining(duration);
                timers.aether$setLitTotalTime(duration);
                if (duration > 0) {
                    changed = true;
                    consumeFuel(blockEntity.items);
                }
            }

            if (timers.aether$getLitTimeRemaining() > 0 && canBurn && recipe != null) {
                int elapsed = timers.aether$getCookingTimer() + 1;
                timers.aether$setCookingTimer(elapsed);
                if (elapsed >= timers.aether$getCookingTotalTime()) {
                    timers.aether$setCookingTimer(0);
                    timers.aether$setCookingTotalTime(recipe.value().cookingTime());
                    blockEntity.burn(result);
                    blockEntity.setRecipeUsed(recipe);
                    changed = true;
                }
            } else {
                timers.aether$setCookingTimer(0);
            }
        } else if (timers.aether$getLitTimeRemaining() <= 0 && timers.aether$getCookingTimer() > 0) {
            timers.aether$setCookingTimer(Mth.clamp(timers.aether$getCookingTimer() - 2, 0, timers.aether$getCookingTotalTime()));
        }

        if (wasLit != (timers.aether$getLitTimeRemaining() > 0)) {
            changed = true;
            state = state.setValue(AbstractFurnaceBlock.LIT, timers.aether$getLitTimeRemaining() > 0);
            level.setBlock(pos, state, 1 | 2);
        }

        if (changed) {
            setChanged(level, pos, state);
        }
    }

    // Remainders are nullable, and may depend on the original stack's components.
    static void consumeFuel(NonNullList<ItemStack> items) {
        ItemStack fuel = items.get(1);
        var remainder = fuel.getCraftingRemainder();
        fuel.shrink(1);
        if (fuel.isEmpty()) {
            items.set(1, remainder == null ? ItemStack.EMPTY : remainder.create());
        }
    }

    private boolean canBurn(ItemStack result) {
        if (result.isEmpty()) return false;
        ItemStack output = this.items.get(2);
        return (output.isEmpty() || ItemStack.isSameItemSameComponents(output, result))
                && output.getCount() + result.getCount() <= this.getMaxStackSize(result);
    }

    private void burn(ItemStack result) {
        ItemStack output = this.items.get(2);
        if (output.isEmpty()) {
            this.items.set(2, result);
        } else {
            output.grow(result.getCount());
        }

        ItemStack input = this.items.getFirst();
        var remainder = input.getCraftingRemainder();
        var resultRemainder = result.getCraftingRemainder();
        input.shrink(1);
        // A filled bucket converted to another filled bucket already returns its container.
        this.remainderItem = ItemStack.EMPTY;
        if (input.isEmpty() && remainder != null && (resultRemainder == null || !remainder.item().equals(resultRemainder.item()))) {
            this.remainderItem = remainder.create();
            this.items.set(0, this.remainderItem);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.remainderItem = input.getBooleanOr("aether:input_remainder", false) ? this.items.getFirst() : ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.remainderItem.isEmpty() && this.remainderItem == this.items.getFirst()) {
            output.putBoolean("aether:input_remainder", true);
        }
    }

    @Override
    public int[] getSlotsForFace(Direction direction) {
        if (direction == Direction.DOWN) {
            return SLOTS_FOR_DOWN;
        } else {
            return direction == Direction.UP ? SLOTS_FOR_UP : SLOTS_FOR_SIDES;
        }
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (index == 2) {
            return false;
        } else if (index != 1) {
            return true;
        } else {
            return this.getBurnDuration(stack) > 0;
        }
    }

    /**
     * Allows the Aether's furnaces to have remaining crafting byproducts extracted (like buckets) alongside product items.
     *
     * @param index     The {@link Integer} for the slot index.
     * @param stack     The {@link ItemStack} trying to be taken from the block.
     * @param direction The {@link Direction} for a face.
     * @return Whether the item can be taken by a hopper through the face, as a {@link Boolean}.
     */
    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        // Only an actual byproduct may leave the input slot, even if no hopper probed it during cooking.
        return direction != Direction.DOWN || index != 0
                || (!this.remainderItem.isEmpty() && this.remainderItem == this.items.getFirst()
                && ItemStack.isSameItemSameComponents(this.remainderItem, stack));
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        super.setItem(index, stack);
        if (this.getLevel() != null) {
            this.getLevel().sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), 1 | 2);
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    protected abstract int getBurnDuration(ItemStack fuelStack);
}
