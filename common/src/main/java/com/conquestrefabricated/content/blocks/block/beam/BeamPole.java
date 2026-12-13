package com.conquestrefabricated.content.blocks.block.beam;

import com.conquestrefabricated.content.blocks.CustomOffsetType;
import com.conquestrefabricated.content.blocks.block.plants.Bush;
import com.conquestrefabricated.core.asset.annotation.Assets;
import com.conquestrefabricated.core.asset.annotation.Model;
import com.conquestrefabricated.core.asset.annotation.State;
import com.conquestrefabricated.core.block.builder.Props;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

@Assets(
        state = @State(name = "%s_pole", template = "parent_beam_pole"),
        item = @Model(name = "item/%s_pole", parent = "block/%s_pole", template = "item/parent_beam_pole"),
        block = {
                @Model(name = "block/%s_pole", template = "block/parent_beam_pole")
        }
)

public class BeamPole extends Bush {

    public BeamPole(Props props) {
        super(props
                .customOffsetType(CustomOffsetType.LAYERS_STATIC)
                .dynamicBounds(true)
        );
    }

    private static final VoxelShape SHAPE = Block.box(7.0D, 0.0D, 7.0D, 9.0D, 16.0D, 9.0D);

    @NotNull
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}