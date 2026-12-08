package com.conquestrefabricated.content.treefarming;

import com.conquestrefabricated.core.block.properties.ModBlockProperties;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;

/**
 * {@code /conquest tree}, for operators: planting a growing tree without a potted seedling, at a chosen pace, and
 * looking at one's progress - for testing growth, and for filming it.
 *
 * <ul>
 *   <li>{@code plant <pos> <species> [days] [seed] [rotation] [delay]}: the species' sapling (as its potting recipe
 *   names it) at {@code pos}, growing {@code days} in-game days a stage (else the config's), with a fixed tree and
 *   turn if given (the same seed and rotation grow the same tree), its first block {@code delay} seconds on;</li>
 *   <li>{@code info <pos>}: the tree's stage and how far it is into the next.</li>
 * </ul>
 */
public final class TreeCommand {

    private static final SimpleCommandExceptionType NO_RECIPE = new SimpleCommandExceptionType(
            Component.literal("No potting recipe grows that species"));
    private static final SimpleCommandExceptionType NO_ROTATION = new SimpleCommandExceptionType(
            Component.literal("Rotation is one of none, clockwise_90, 180, counterclockwise_90"));

    private TreeCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("conquest").then(Commands.literal("tree")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("plant").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("species", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(PottingRecipe.species(c.getSource().getServer()), b))
                                .executes(c -> plant(c, 0.0, null, null, 0.0))
                                .then(Commands.argument("days", DoubleArgumentType.doubleArg(0.0))
                                        .executes(c -> plant(c, days(c), null, null, 0.0))
                                        .then(Commands.argument("seed", LongArgumentType.longArg())
                                                .executes(c -> plant(c, days(c), LongArgumentType.getLong(c, "seed"), null, 0.0))
                                                .then(Commands.argument("rotation", StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                                                Arrays.stream(Rotation.values()).map(Rotation::getSerializedName), b))
                                                        .executes(c -> plant(c, days(c), LongArgumentType.getLong(c, "seed"), rotation(c), 0.0))
                                                        .then(Commands.argument("delay", DoubleArgumentType.doubleArg(0.0))
                                                                .executes(c -> plant(c, days(c), LongArgumentType.getLong(c, "seed"), rotation(c),
                                                                        DoubleArgumentType.getDouble(c, "delay"))))))))))
                .then(Commands.literal("info").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(TreeCommand::info)))));
    }

    private static double days(CommandContext<CommandSourceStack> c) {
        return DoubleArgumentType.getDouble(c, "days");
    }

    private static Rotation rotation(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "rotation");
        for (Rotation rotation : Rotation.values()) {
            if (rotation.getSerializedName().equals(name)) {
                return rotation;
            }
        }
        throw NO_ROTATION.create();
    }

    private static int plant(CommandContext<CommandSourceStack> c, double days, @Nullable Long seed, @Nullable Rotation rotation,
                             double delaySeconds) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, level, "pos");
        String species = StringArgumentType.getString(c, "species").toLowerCase(Locale.ROOT);
        PottingRecipe recipe = PottingRecipe.forSpecies(level.getServer(), species);
        if (recipe == null) {
            throw NO_RECIPE.create();
        }
        Block sapling = recipe.sapling().value();
        BlockState state = sapling.defaultBlockState();
        boolean grows = TreeGrowth.get().stages(level, species) > 0;
        if (grows && state.hasProperty(ModBlockProperties.GROWTH_DISABLED)) {
            state = state.setValue(ModBlockProperties.GROWTH_DISABLED, true);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (!grows) {
            source.sendSuccess(() -> Component.literal("Planted an ordinary " + species + " sapling: Conquest of Arborea doesn't grow "
                    + species), true);
            return 1;
        }
        long theSeed = seed != null ? seed : level.getRandom().nextLong();
        Rotation theRotation = rotation != null ? rotation : Rotation.values()[level.getRandom().nextInt(4)];
        long pace = days > 0.0 ? Math.max(1L, Math.round(days * TreeFarming.DAY)) : 0L;
        long delay = Math.round(delaySeconds * 20.0);
        GrowingTrees.of(level).plant(level, pos, species, sapling, theSeed, theRotation, pace, delay);
        String paceText = pace > 0 ? String.format(Locale.ROOT, "%.4g days (%d ticks) a stage", days, pace) : "the config's pace";
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Planted %s at %d %d %d: seed %d, %s, %s",
                species, pos.getX(), pos.getY(), pos.getZ(), theSeed, theRotation.getSerializedName(), paceText)), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPosArgument.getBlockPos(c, "pos");
        GrowingTree tree = GrowingTrees.of(level).at(pos);
        if (tree == null) {
            source.sendFailure(Component.literal("No growing tree was planted there (or it has finished growing)"));
            return 0;
        }
        long now = GrowingTrees.now(level, pos);
        double share = tree.span() <= 0 ? 0.0 : Math.min(1.0, Math.max(0.0, (now - tree.start()) / (double) tree.span()));
        String pace = "";
        if (!GrowthClock.GAME.equals(GrowingTrees.clockId(level))) {
            double rate = GrowingTrees.rate(level, pos);
            pace = rate <= 0.0 ? "; too cold to grow here at the moment"
                    : String.format(Locale.ROOT, "; growing at %.0f%% of full speed with the season", rate * 100.0);
        }
        String seasonal = pace;
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s, stage %d (%s), growing into stage %d: %d of %d blocks, %.0f%% of its time%s; seed %d, %s",
                tree.species(), tree.stage(), tree.schematic().isEmpty() ? "sapling" : tree.schematic(), tree.stage() + 1,
                tree.applied(), tree.total(), share * 100.0, seasonal, tree.seed(), tree.rotation().getSerializedName())), false);
        return 1;
    }
}
