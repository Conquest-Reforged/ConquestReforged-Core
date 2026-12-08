package com.conquestrefabricated.content.blocks.block.directional;

import com.conquestrefabricated.content.blocks.BlockVoxelShapes;
import com.conquestrefabricated.content.blocks.util.Interactions;
import com.conquestrefabricated.content.blocks.util.PlacementHelper;
import com.conquestrefabricated.core.block.base.WaterloggedHorizontalDirectionalShape;
import com.conquestrefabricated.core.block.properties.DirectionalHalf;
import com.conquestrefabricated.core.block.properties.Third;
import com.conquestrefabricated.core.block.properties.VerticalSegment;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static com.conquestrefabricated.core.block.properties.ModBlockProperties.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOOR_HINGE;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HALF;

/**
 * A slender piece facing one of the four horizontal directions, such as a slanted beam, brace or board,
 * whose hit box is a coarse box around a thin model. Waterloggable; the mallet cycles {@link #primaryCycle()}
 * and, while sneaking, {@link #secondaryCycle()}.
 *
 * <p>Most kinds have {@code extension} (end stubs: none, bottom, top, both). Mirroring keeps the model's
 * mirror image: the hinge swaps sides, kinds that cross the block's corner turn with
 * {@link PlacementHelper#mirrorCornerDirection}, and {@link #mirrorParts} swaps any other left/right part.</p>
 *
 * This contains the following static classes:
 * - Extendable (facing + extension, nearly full-block hit box)
 *    - FrontBack (+ front/back half)
 *    - Hinged (+ hinge)
 *    - HingedToggle (+ hinge + toggle)
 *    - TopBottom (+ bottom/top half)
 *    - HingedTopBottom (+ hinge + bottom/top half)
 *    - Quarters (+ which quarter of the height)
 *    - HingedQuarters (+ hinge + which quarter of the height)
 *    - Thirds (+ bottom/middle/top)
 * - ThirdsToggle (bottom/middle/top + toggle, quarter-slab hit box)
 *    - Hinged (+ hinge)
 * - TopBottomVariant4 (bottom/top half + 4 variants)
 */
public abstract class HorizontalBeamShape extends WaterloggedHorizontalDirectionalShape {

    public HorizontalBeamShape(Properties properties) {
        super(properties);
    }

    /**
     * Nothing: the models are slender sticks and boards even where the hit box fills a whole face
     * (quarter and half slabs, the 15.5 px block), so a face next to one must never be culled.
     */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return Shapes.empty();
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    // ---- cycling -----------------------------------------------------------------------------

    /** Cycled by the mallet; {@code null} if the block has nothing to cycle. */
    @Nullable
    protected Property<?> primaryCycle() {
        return null;
    }

    /** Cycled by the mallet while sneaking. */
    @Nullable
    protected Property<?> secondaryCycle() {
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return Interactions.onUseCycleItem(player, level, pos, state, primaryCycle(), secondaryCycle());
    }

    // ---- mirroring ---------------------------------------------------------------------------

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        state = crossesCorner()
                ? PlacementHelper.mirrorCornerDirection(state, mirror, DIRECTION, super::mirror)
                : super.mirror(state, mirror);
        if (state.hasProperty(DOOR_HINGE)) {
            state = state.cycle(DOOR_HINGE);
        }
        return mirrorParts(state);
    }

    /** Whether the model runs across the block's corner, so that its mirror image crosses the other corner. */
    protected boolean crossesCorner() {
        return false;
    }

    /** Swaps left and right parts that are not the hinge; no change by default. */
    protected BlockState mirrorParts(BlockState state) {
        return state;
    }

    protected static int directionIndex(Direction direction) {
        return switch (direction) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    // =========================================================================================
    // With end stubs
    // =========================================================================================

    /** Facing + extension, a nearly full-block hit box. */
    public static class Extendable extends HorizontalBeamShape {

        public Extendable(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(DIRECTION, Direction.NORTH).setValue(EXTENSION_4, 1));
        }

        @Override
        protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(EXTENSION_4);
        }

        @Override
        public VoxelShape getShape(BlockState state) {
            return BlockVoxelShapes.diagonalBoardShape;
        }

        @Override
        protected Property<?> primaryCycle() {
            return EXTENSION_4;
        }

        /** + front/back half, a half-block hit box. */
        public static class FrontBack extends Extendable {

            public FrontBack(Properties properties) {
                super(properties);
                registerDefaultState(defaultBlockState().setValue(HALF_FRONTBACK, DirectionalHalf.FRONT));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(HALF_FRONTBACK);
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                Direction side = state.getValue(DIRECTION);
                if (state.getValue(HALF_FRONTBACK) == DirectionalHalf.FRONT) {
                    side = side.getOpposite();
                }
                return BlockVoxelShapes.verticalSlabShapes.get(directionIndex(side));
            }

            @Override
            protected Property<?> secondaryCycle() {
                return HALF_FRONTBACK;
            }
        }

        /** + hinge. */
        public static class Hinged extends Extendable {

            private final Map<Direction, VoxelShape> shapes;

            public Hinged(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties);
                this.shapes = shapes;
                registerDefaultState(defaultBlockState().setValue(DOOR_HINGE, DoorHingeSide.LEFT));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(DOOR_HINGE);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(DOOR_HINGE, PlacementHelper.clickedHinge(context));
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                return shapes.get(state.getValue(DIRECTION));
            }
        }

        /** + hinge + toggle. */
        public static class HingedToggle extends Hinged {

            public HingedToggle(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties, shapes);
                registerDefaultState(defaultBlockState().setValue(TOGGLE_BOOLEAN, false));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(TOGGLE_BOOLEAN);
            }

            @Override
            protected Property<?> secondaryCycle() {
                return TOGGLE_BOOLEAN;
            }
        }

        /** + bottom/top half. */
        public static class TopBottom extends Extendable {

            private final List<VoxelShape> shapes;

            /**
             * @param shapes 4 shapes (north-south bottom, east-west bottom, north-south top, east-west top)
             *               or 8 (bottom N/E/S/W, then top N/E/S/W)
             */
            public TopBottom(Properties properties, List<VoxelShape> shapes) {
                super(properties);
                this.shapes = shapes;
                registerDefaultState(defaultBlockState().setValue(HALF, Half.BOTTOM));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(HALF);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(HALF, PlacementHelper.clickedHalf(context));
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                boolean bottom = state.getValue(HALF) == Half.BOTTOM;
                if (shapes.size() == 4) {
                    boolean xAxis = state.getValue(DIRECTION).getAxis() == Direction.Axis.X;
                    return shapes.get((bottom ? 0 : 2) + (xAxis ? 1 : 0));
                }
                return shapes.get((bottom ? 0 : 4) + directionIndex(state.getValue(DIRECTION)));
            }
        }

        /** + hinge + bottom/top half. */
        public static class HingedTopBottom extends Hinged {

            public HingedTopBottom(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties, shapes);
                registerDefaultState(defaultBlockState().setValue(HALF, Half.BOTTOM));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(HALF);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(HALF, PlacementHelper.clickedHalf(context));
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                VoxelShape shape = super.getShape(state);
                return state.getValue(HALF) == Half.BOTTOM ? shape : shape.move(0.0, 0.5, 0.0);
            }
        }

        /** + which quarter of the height (bottom, middle1, middle2, top). */
        public static class Quarters extends Extendable {

            private final Map<Direction, VoxelShape> shapes;

            public Quarters(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties);
                this.shapes = shapes;
                registerDefaultState(defaultBlockState().setValue(PART_VERTICAL, VerticalSegment.BOTTOM));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(PART_VERTICAL);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(PART_VERTICAL, PlacementHelper.clickedSegment(context));
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                VoxelShape shape = shapes.get(state.getValue(DIRECTION));
                return switch (state.getValue(PART_VERTICAL)) {
                    case BOTTOM -> shape;
                    case MIDDLE1 -> shape.move(0.0, 0.25, 0.0);
                    case MIDDLE2 -> shape.move(0.0, 0.5, 0.0);
                    case TOP -> shape.move(0.0, 0.75, 0.0);
                };
            }
        }

        /** + hinge + which quarter of the height. */
        public static class HingedQuarters extends Quarters {

            public HingedQuarters(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties, shapes);
                registerDefaultState(defaultBlockState().setValue(DOOR_HINGE, DoorHingeSide.LEFT));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(DOOR_HINGE);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(DOOR_HINGE, PlacementHelper.clickedHinge(context));
            }
        }

        /** + bottom/middle/top. */
        public static class Thirds extends Extendable {

            private final Map<Direction, VoxelShape> shapes;

            public Thirds(Properties properties, Map<Direction, VoxelShape> shapes) {
                super(properties);
                this.shapes = shapes;
                registerDefaultState(defaultBlockState().setValue(HALF_UPMIDDLEDOWN, Third.BOTTOM));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(HALF_UPMIDDLEDOWN);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(HALF_UPMIDDLEDOWN, PlacementHelper.clickedThird(context));
            }

            @Override
            public VoxelShape getShape(BlockState state) {
                VoxelShape shape = shapes.get(state.getValue(DIRECTION));
                return switch (state.getValue(HALF_UPMIDDLEDOWN)) {
                    case MIDDLE -> shape.move(0.0, 0.375, 0.0);
                    case TOP -> shape.move(0.0, 0.75, 0.0);
                    default -> shape;
                };
            }
        }
    }

    // =========================================================================================
    // Without end stubs
    // =========================================================================================

    /** Bottom/middle/top + toggle, a quarter-slab hit box. */
    public static class ThirdsToggle extends HorizontalBeamShape {

        public ThirdsToggle(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(DIRECTION, Direction.NORTH)
                    .setValue(HALF_UPMIDDLEDOWN, Third.BOTTOM).setValue(TOGGLE_BOOLEAN, false));
        }

        @Override
        protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HALF_UPMIDDLEDOWN, TOGGLE_BOOLEAN);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(HALF_UPMIDDLEDOWN, PlacementHelper.clickedThird(context));
        }

        @Override
        public VoxelShape getShape(BlockState state) {
            return BlockVoxelShapes.quarterSlabShapes.get(switch (state.getValue(HALF_UPMIDDLEDOWN)) {
                case BOTTOM -> 0;
                case MIDDLE -> 1;
                case TOP -> 2;
            });
        }

        @Override
        protected Property<?> primaryCycle() {
            return TOGGLE_BOOLEAN;
        }

        /** + hinge. */
        public static class Hinged extends ThirdsToggle {

            public Hinged(Properties properties) {
                super(properties);
                registerDefaultState(defaultBlockState().setValue(DOOR_HINGE, DoorHingeSide.LEFT));
            }

            @Override
            protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
                super.addProperties(builder);
                builder.add(DOOR_HINGE);
            }

            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return super.getStateForPlacement(context).setValue(DOOR_HINGE, PlacementHelper.clickedHinge(context));
            }
        }
    }

    /** Bottom/top half + 4 variants. */
    public static class TopBottomVariant4 extends HorizontalBeamShape {

        private final Map<Direction, VoxelShape> shapes;

        public TopBottomVariant4(Properties properties, Map<Direction, VoxelShape> shapes) {
            super(properties);
            this.shapes = shapes;
            registerDefaultState(defaultBlockState().setValue(DIRECTION, Direction.NORTH)
                    .setValue(HALF, Half.BOTTOM).setValue(VARIANT_4, 1));
        }

        @Override
        protected void addProperties(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HALF, VARIANT_4);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(HALF, PlacementHelper.clickedHalf(context));
        }

        @Override
        public VoxelShape getShape(BlockState state) {
            return shapes.get(state.getValue(DIRECTION));
        }

        @Override
        protected Property<?> primaryCycle() {
            return VARIANT_4;
        }
    }
}
