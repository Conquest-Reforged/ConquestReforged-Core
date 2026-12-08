package com.conquestrefabricated.content.blocks.block.directional;

import com.conquestrefabricated.content.blocks.util.Interactions;
import com.conquestrefabricated.core.block.base.Shape;
import com.conquestrefabricated.core.block.properties.Facing8;
import com.conquestrefabricated.core.block.properties.Waterloggable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.conquestrefabricated.core.block.properties.ModBlockProperties.EXTENSION_4;
import static com.conquestrefabricated.core.block.properties.ModBlockProperties.FACING_8;
import static com.conquestrefabricated.core.block.properties.ModBlockProperties.TOGGLE_BOOLEAN;

/**
 * A slender piece facing one of eight horizontal directions ({@link Facing8}: the four of
 * {@code facing} and the corners between them), with end stubs ({@code extension}, cycled by the mallet).
 * Waterloggable; like {@link HorizontalBeamShape}, its hit box never culls a neighbour's face.
 *
 * This contains the following static classes:
 * - Toggle (+ toggle, front or back half; cycled while sneaking)
 */
public class OrdinalBeamShape extends Shape implements Waterloggable {

    protected final List<VoxelShape> shapes;

    /** @param shapes one hit box per {@link Facing8}, in its order */
    public OrdinalBeamShape(Properties properties, List<VoxelShape> shapes) {
        super(properties);
        this.shapes = shapes;
        registerDefaultState(stateDefinition.any().setValue(FACING_8, Facing8.NORTH).setValue(EXTENSION_4, 1).setValue(WATERLOGGED, false));
    }

    @Override
    protected final void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING_8, EXTENSION_4, WATERLOGGED);
        addProperties(builder);
    }

    protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING_8, Facing8.fromYaw(context.getRotation()))
                .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    public VoxelShape getShape(BlockState state) {
        return shapes.get(state.getValue(FACING_8).ordinal());
    }

    /** Nothing: see {@link HorizontalBeamShape#getOcclusionShape}. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return Shapes.empty();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING_8, state.getValue(FACING_8).rotate(rotation));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING_8, state.getValue(FACING_8).mirror(mirror));
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return Waterloggable.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return Interactions.onUseCycleItem(player, level, pos, state, EXTENSION_4, secondaryCycle());
    }

    /** Cycled by the mallet while sneaking; {@code null} if nothing. */
    @Nullable
    protected Property<?> secondaryCycle() {
        return null;
    }

    /** + toggle, which of the two halves of a two-block run this block is (hit box: that half). */
    public static class Toggle extends OrdinalBeamShape {

        public Toggle(Properties properties, List<VoxelShape> shapes) {
            super(properties, shapes);
            registerDefaultState(defaultBlockState().setValue(TOGGLE_BOOLEAN, false));
        }

        @Override
        protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(TOGGLE_BOOLEAN);
        }

        @Override
        public VoxelShape getShape(BlockState state) {
            int facing = state.getValue(FACING_8).ordinal();
            return shapes.get(state.getValue(TOGGLE_BOOLEAN) ? facing : (facing + 4) % 8);
        }

        @Override
        protected Property<?> secondaryCycle() {
            return TOGGLE_BOOLEAN;
        }
    }
}
