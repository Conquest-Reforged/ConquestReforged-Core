package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.content.salt.Salt;
import com.conquestrefabricated.core.block.properties.ModBlockProperties;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * A seed in a pot of soil, growing into a sapling: see {@link Seedling} for what it carries and how it grows.
 *
 * <p>Water it by using it on water (fresh - sea water is refused) or by clicking a water bottle or bucket onto it
 * in an inventory; the bar shows how much water is left. Once grown, use it on the ground to plant the sapling:
 * the pot comes back, and if Conquest of Arborea can grow the species the sapling is handed to
 * {@link GrowingTrees} - otherwise it is planted as an ordinary sapling.</p>
 */
public class PottedSeedlingItem extends Item {

    public static final int WATER_COLOUR = 0x3F76E4;

    public PottedSeedlingItem(Properties properties) {
        super(properties);
    }

    public static @Nullable Seedling seedling(ItemStack stack) {
        return stack.get(TreeFarmingComponents.SEEDLING);
    }

    /** The seedling as it is now, by the server's clock or (with no level) the client's. */
    public static @Nullable Seedling current(ItemStack stack, @Nullable Level level) {
        Seedling seedling = seedling(stack);
        return seedling == null ? null : seedling.at(TreeFarming.now(level));
    }

    @Override
    public Component getName(ItemStack stack) {
        Seedling seedling = seedling(stack);
        if (seedling == null) {
            return super.getName(stack);
        }
        return Component.translatable(getDescriptionId() + ".of", speciesName(seedling.species()));
    }

    public static Component speciesName(String species) {
        return Component.translatable("tree_species.conquest." + species.toLowerCase(Locale.ROOT));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        Seedling seedling = current(stack, null);
        if (seedling == null) {
            return;
        }
        tooltip.accept(Component.translatable("tooltip.conquest.seedling.potted",
                seedling.soil().value().getDefaultInstance().getHoverName(), seedling.pot().value().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.GRAY));
        if (seedling.grown()) {
            tooltip.accept(Component.translatable("tooltip.conquest.seedling.grown").withStyle(ChatFormatting.GREEN));
            return;
        }
        if (!seedling.started() || seedling.water() <= 0.0F) {
            tooltip.accept(Component.translatable("tooltip.conquest.seedling.dry", seedling.growthPercent()).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.accept(Component.translatable("tooltip.conquest.seedling.growing", seedling.growthPercent(), days(seedling.daysLeft()))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.accept(Component.translatable("tooltip.conquest.seedling.water", days(seedling.daysOfWater()))
                    .withStyle(ChatFormatting.BLUE));
        }
        if (flag.isAdvanced()) {
            tooltip.accept(Component.literal(seedling.species() + " -> " + seedling.sapling().getRegisteredName()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Days as shown in a tooltip: to the half day below ten, whole days above. */
    private static String days(double days) {
        return days < 10.0 ? String.format(Locale.ROOT, "%.1f", Math.ceil(days * 2.0) / 2.0) : Long.toString(Math.round(Math.ceil(days)));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        Seedling seedling = seedling(stack);
        return seedling != null && !seedling.grown();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Seedling seedling = current(stack, null);
        return seedling == null ? 0 : Math.round(13.0F * seedling.water());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return WATER_COLOUR;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        start(stack, level);
    }

    @Override
    public void onCraftedPostProcess(ItemStack stack, Level level) {
        start(stack, level);
    }

    /** Puts a newly potted seedling on the clock. */
    private static void start(ItemStack stack, Level level) {
        Seedling seedling = seedling(stack);
        if (seedling != null && !seedling.started() && !level.isClientSide()) {
            stack.set(TreeFarmingComponents.SEEDLING, seedling.at(level.getGameTime()));
        }
    }

    private static boolean water(ItemStack stack, Level level) {
        Seedling seedling = seedling(stack);
        if (seedling == null) {
            return false;
        }
        stack.set(TreeFarmingComponents.SEEDLING, seedling.watered(TreeFarming.now(level)));
        return true;
    }

    /** Dipping the pot in water. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (seedling(stack) == null) {
            return InteractionResult.PASS;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
            return InteractionResult.PASS;
        }
        if (Salt.isSeaSource(level, hit.getBlockPos())) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.conquest.seedling.salt_water"));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            water(stack, level);
        }
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    /** A water bottle or bucket clicked onto the seedling in an inventory waters it. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || seedling(stack) == null || !slot.allowModification(player)) {
            return false;
        }
        ItemStack empty;
        if (other.is(Items.POTION) && other.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            empty = new ItemStack(Items.GLASS_BOTTLE);
        } else if (other.is(Items.WATER_BUCKET)) {
            empty = new ItemStack(Items.BUCKET);
        } else {
            return false;
        }
        water(stack, player.level());
        if (!player.hasInfiniteMaterials()) {
            if (other.getCount() == 1) {
                carried.set(empty);
            } else {
                other.shrink(1);
                if (!player.getInventory().add(empty)) {
                    player.drop(empty, false);
                }
            }
        }
        player.playSound(SoundEvents.BOTTLE_EMPTY, 1.0F, 1.0F);
        return true;
    }

    /** Planting a grown seedling. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        Seedling seedling = current(stack, level);
        if (seedling == null) {
            return InteractionResult.PASS;
        }
        BlockPlaceContext place = new BlockPlaceContext(context);
        BlockPos pos = place.getClickedPos();
        if (!place.replacingClickedOnBlock() && context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        if (!level.getBlockState(pos).canBeReplaced(place) || !TreeFarming.isGround(level.getBlockState(pos.below()))) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (!seedling.grown()) {
            if (player != null && !level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.conquest.seedling.not_grown", seedling.growthPercent()));
            }
            return InteractionResult.FAIL;
        }
        Block sapling = seedling.sapling().value();
        BlockState state = sapling.getStateForPlacement(place);
        if (state == null || !state.canSurvive(level, pos)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            boolean grows = TreeGrowth.get().stages(server, seedling.species()) > 0;
            if (grows && state.hasProperty(ModBlockProperties.GROWTH_DISABLED)) {
                // Arborea grows it; vanilla's own growth would make a vanilla tree first.
                state = state.setValue(ModBlockProperties.GROWTH_DISABLED, true);
            }
            if (!level.setBlock(pos, state, Block.UPDATE_ALL)) {
                return InteractionResult.FAIL;
            }
            if (grows) {
                GrowingTrees.of(server).plant(server, pos, seedling.species(), sapling);
            }
            SoundType sound = state.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, state));
            ItemStack pot = new ItemStack(seedling.pot());
            stack.consume(1, player);
            if (player != null && !pot.isEmpty() && !player.getInventory().add(pot)) {
                player.drop(pot, false);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
