package com.conquestrefabricated.content.blocks.block.beam;

import com.conquestrefabricated.content.blocks.BlockVoxelShapes;
import com.conquestrefabricated.content.blocks.block.directional.HorizontalBeamShape;
import com.conquestrefabricated.content.blocks.block.directional.OrdinalBeamShape;
import com.conquestrefabricated.core.asset.annotation.Assets;
import com.conquestrefabricated.core.asset.annotation.Model;
import com.conquestrefabricated.core.asset.annotation.State;
import com.conquestrefabricated.core.block.properties.ModBlockProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Diagonal beams, side beams and boards (merged from Conquest: Architects), one class per kind so that every
 * beam family gets each kind through {@link #TYPES} (added to {@code BlockTypeLists.strippedLogShapes}) and datagen can tell them apart.
 * Their behaviour comes from {@link HorizontalBeamShape} and {@link OrdinalBeamShape}.
 *
 * <p>Block ids are {@code <family>_<suffix>}, e.g. {@code oak_wood_beam_diagonal}. The Architects
 * name of each kind is in its comment. Models come from {@code conquest:block/templates/beam_diagonals}
 * (built by tools/architects_beams) and have one {@code registerBeam<Kind>} datagen method each in {@code ModModelProvider}.</p>
 */
public final class BeamDiagonals {

    private BeamDiagonals() {
    }

    public static final List<Class<? extends Block>> TYPES = List.of(
            Diagonal.class, DiagonalSide.class,
            HalfDiagonal.class, HalfDiagonalSide.class,
            SteeperDiagonal.class, SteeperDiagonalSide.class,
            ShallowDiagonal.class, ShallowDiagonalSide.class,
            CornerShallowDiagonal.class, CornerHalfDiagonal.class,
            HorizontalDiagonal.class, HorizontalHalfDiagonal.class,
            DiagonalLintel.class, HalfDiagonalLintel.class,
            DiagonalBoard.class, HalfDiagonalBoard.class, SteeperDiagonalBoard.class,
            HorizontalSideBeam.class, SideBeam.class);

    // ---- diagonals (Architects diagonal_<wood>_beam ...) -----------------------------------------

    /** diagonal_&lt;wood&gt;_beam: 45 degrees, 8 directions. */
    @Assets(state = @State(name = "%s_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_diagonal", parent = "block/%s_diagonal_inventory", template = "item/parent_beam"))
    public static class Diagonal extends OrdinalBeamShape {
        public Diagonal(Properties properties) {
            super(properties, BlockVoxelShapes.diagonalBeamShapes);
        }
    }

    /** diagonal_&lt;wood&gt;_side_beam: 45 degrees against a wall. */
    @Assets(state = @State(name = "%s_diagonal_side", template = "parent_beam"),
            item = @Model(name = "item/%s_diagonal_side", parent = "block/%s_diagonal_side_inventory", template = "item/parent_beam"))
    public static class DiagonalSide extends HorizontalBeamShape.Extendable.Hinged {
        public DiagonalSide(Properties properties) {
            super(properties, BlockVoxelShapes.diagonalSideBeamShapes);
        }
    }

    /** half_diagonal_&lt;wood&gt;_beam: half a block rise per block. */
    @Assets(state = @State(name = "%s_half_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_half_diagonal", parent = "block/%s_half_diagonal_inventory", template = "item/parent_beam"))
    public static class HalfDiagonal extends HorizontalBeamShape.Extendable.TopBottom {
        public HalfDiagonal(Properties properties) {
            super(properties, BlockVoxelShapes.halfDiagonalBeamShapes);
        }
    }

    /** half_diagonal_&lt;wood&gt;_side_beam. */
    @Assets(state = @State(name = "%s_half_diagonal_side", template = "parent_beam"),
            item = @Model(name = "item/%s_half_diagonal_side", parent = "block/%s_half_diagonal_side_inventory", template = "item/parent_beam"))
    public static class HalfDiagonalSide extends HorizontalBeamShape.Extendable.HingedTopBottom {
        public HalfDiagonalSide(Properties properties) {
            super(properties, BlockVoxelShapes.halfDiagonalSideBeamShapes);
        }
    }

    /** steeper_diagonal_&lt;wood&gt;_beam: two blocks rise per block, 8 directions, toggle = front/back half. */
    @Assets(state = @State(name = "%s_steeper_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_steeper_diagonal", parent = "block/%s_steeper_diagonal_inventory", template = "item/parent_beam"))
    public static class SteeperDiagonal extends OrdinalBeamShape.Toggle {
        public SteeperDiagonal(Properties properties) {
            super(properties, BlockVoxelShapes.steeperDiagonalBeamShapes);
        }
    }

    /** steeper_diagonal_&lt;wood&gt;_side_beam: toggle = inner/outer half. */
    @Assets(state = @State(name = "%s_steeper_diagonal_side", template = "parent_beam"),
            item = @Model(name = "item/%s_steeper_diagonal_side", parent = "block/%s_steeper_diagonal_side_inventory", template = "item/parent_beam"))
    public static class SteeperDiagonalSide extends HorizontalBeamShape.Extendable.HingedToggle {
        public SteeperDiagonalSide(Properties properties) {
            super(properties, BlockVoxelShapes.diagonalSideBeamShapes);
        }
    }

    /** shallow_diagonal_&lt;wood&gt;_beam: a quarter block rise per block, four heights. */
    @Assets(state = @State(name = "%s_shallow_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_shallow_diagonal", parent = "block/%s_shallow_diagonal_inventory", template = "item/parent_beam"))
    public static class ShallowDiagonal extends HorizontalBeamShape.Extendable.Quarters {
        public ShallowDiagonal(Properties properties) {
            super(properties, BlockVoxelShapes.shallowDiagonalBeamShapes);
        }
    }

    /** shallow_diagonal_&lt;wood&gt;_side_beam. */
    @Assets(state = @State(name = "%s_shallow_diagonal_side", template = "parent_beam"),
            item = @Model(name = "item/%s_shallow_diagonal_side", parent = "block/%s_shallow_diagonal_side_inventory", template = "item/parent_beam"))
    public static class ShallowDiagonalSide extends HorizontalBeamShape.Extendable.HingedQuarters {
        public ShallowDiagonalSide(Properties properties) {
            super(properties, BlockVoxelShapes.shallowDiagonalSideBeamShapes);
        }
    }

    /** corner_shallow_diagonal_&lt;wood&gt;_beam: shallow, across the corner. */
    @Assets(state = @State(name = "%s_corner_shallow_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_corner_shallow_diagonal", parent = "block/%s_corner_shallow_diagonal_inventory", template = "item/parent_beam"))
    public static class CornerShallowDiagonal extends HorizontalBeamShape.Extendable.Quarters {
        public CornerShallowDiagonal(Properties properties) {
            super(properties, BlockVoxelShapes.cornerShallowDiagonalBeamShapes);
        }

        @Override
        protected boolean crossesCorner() {
            return true;
        }
    }

    /** corner_half_diagonal_&lt;wood&gt;_beam: half rise, across the corner. */
    @Assets(state = @State(name = "%s_corner_half_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_corner_half_diagonal", parent = "block/%s_corner_half_diagonal_inventory", template = "item/parent_beam"))
    public static class CornerHalfDiagonal extends HorizontalBeamShape.Extendable.TopBottom {
        public CornerHalfDiagonal(Properties properties) {
            super(properties, BlockVoxelShapes.halfBlockShapes);
        }

        @Override
        protected boolean crossesCorner() {
            return true;
        }
    }

    /** horizontal_diagonal_&lt;wood&gt;_beam: lying flat, 45 degrees in plan. */
    @Assets(state = @State(name = "%s_horizontal_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_horizontal_diagonal", parent = "block/%s_horizontal_diagonal_inventory", template = "item/parent_beam"))
    public static class HorizontalDiagonal extends HorizontalBeamShape.ThirdsToggle {
        public HorizontalDiagonal(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean crossesCorner() {
            return true;
        }
    }

    /** horizontal_half_diagonal_&lt;wood&gt;_beam: lying flat, half a block across per block. */
    @Assets(state = @State(name = "%s_horizontal_half_diagonal", template = "parent_beam"),
            item = @Model(name = "item/%s_horizontal_half_diagonal", parent = "block/%s_horizontal_half_diagonal_inventory", template = "item/parent_beam"))
    public static class HorizontalHalfDiagonal extends HorizontalBeamShape.ThirdsToggle.Hinged {
        public HorizontalHalfDiagonal(Properties properties) {
            super(properties);
        }
    }

    /** diagonal_&lt;wood&gt;_lintel. */
    @Assets(state = @State(name = "%s_diagonal_lintel", template = "parent_beam"),
            item = @Model(name = "item/%s_diagonal_lintel", parent = "block/%s_diagonal_lintel_inventory", template = "item/parent_beam"))
    public static class DiagonalLintel extends HorizontalBeamShape.ThirdsToggle {
        public DiagonalLintel(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean crossesCorner() {
            return true;
        }
    }

    /** half_diagonal_&lt;wood&gt;_lintel. */
    @Assets(state = @State(name = "%s_half_diagonal_lintel", template = "parent_beam"),
            item = @Model(name = "item/%s_half_diagonal_lintel", parent = "block/%s_half_diagonal_lintel_inventory", template = "item/parent_beam"))
    public static class HalfDiagonalLintel extends HorizontalBeamShape.ThirdsToggle.Hinged {
        public HalfDiagonalLintel(Properties properties) {
            super(properties);
        }
    }

    // ---- boards -------------------------------------------------------------------------------

    /** diagonal_&lt;wood&gt;_board. */
    @Assets(state = @State(name = "%s_diagonal_board", template = "parent_beam"),
            item = @Model(name = "item/%s_diagonal_board", parent = "block/%s_diagonal_board_inventory", template = "item/parent_beam"))
    public static class DiagonalBoard extends HorizontalBeamShape.Extendable {
        public DiagonalBoard(Properties properties) {
            super(properties);
        }
    }

    /** half_diagonal_&lt;wood&gt;_board. */
    @Assets(state = @State(name = "%s_half_diagonal_board", template = "parent_beam"),
            item = @Model(name = "item/%s_half_diagonal_board", parent = "block/%s_half_diagonal_board_inventory", template = "item/parent_beam"))
    public static class HalfDiagonalBoard extends HorizontalBeamShape.Extendable.TopBottom {
        public HalfDiagonalBoard(Properties properties) {
            super(properties, BlockVoxelShapes.halfBlockShapes);
        }
    }

    /** steeper_diagonal_&lt;wood&gt;_board. */
    @Assets(state = @State(name = "%s_steeper_diagonal_board", template = "parent_beam"),
            item = @Model(name = "item/%s_steeper_diagonal_board", parent = "block/%s_steeper_diagonal_board_inventory", template = "item/parent_beam"))
    public static class SteeperDiagonalBoard extends HorizontalBeamShape.Extendable.FrontBack {
        public SteeperDiagonalBoard(Properties properties) {
            super(properties);
        }
    }

    // ---- wall beams ---------------------------------------------------------------------------

    /** horizontal_&lt;wood&gt;_side_beam: against a wall at three heights. */
    @Assets(state = @State(name = "%s_horizontal_side_beam", template = "parent_beam"),
            item = @Model(name = "item/%s_horizontal_side_beam", parent = "block/%s_horizontal_side_beam_inventory", template = "item/parent_beam"))
    public static class HorizontalSideBeam extends HorizontalBeamShape.Extendable.Thirds {
        public HorizontalSideBeam(Properties properties) {
            super(properties, BlockVoxelShapes.horizontalSideBeamShapes);
        }

        /** Extensions 2 and 3 reach out to opposite sides. */
        @Override
        protected BlockState mirrorParts(BlockState state) {
            int extension = state.getValue(ModBlockProperties.EXTENSION_4);
            return extension == 2 || extension == 3 ? state.setValue(ModBlockProperties.EXTENSION_4, 5 - extension) : state;
        }
    }

    /** side_&lt;wood&gt;_beam: wall beam with four joint variants. */
    @Assets(state = @State(name = "%s_side_beam", template = "parent_beam"),
            item = @Model(name = "item/%s_side_beam", parent = "block/%s_side_beam_inventory", template = "item/parent_beam"))
    public static class SideBeam extends HorizontalBeamShape.TopBottomVariant4 {
        public SideBeam(Properties properties) {
            super(properties, BlockVoxelShapes.diagonalSideBeamShapes);
        }

        /** Variants 2 and 3 are left- and right-hand joints. */
        @Override
        protected BlockState mirrorParts(BlockState state) {
            int variant = state.getValue(ModBlockProperties.VARIANT_4);
            return variant == 2 || variant == 3 ? state.setValue(ModBlockProperties.VARIANT_4, 5 - variant) : state;
        }
    }
}
