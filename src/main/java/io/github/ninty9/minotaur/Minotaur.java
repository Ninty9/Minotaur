package io.github.ninty9.minotaur;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.CommandBlockBlockEntity;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockBox;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static net.minecraft.server.command.CommandManager.literal;
import static net.minecraft.server.command.CommandManager.argument;


public class Minotaur implements ModInitializer {

    // Storage for block state to template mappings
    private static final Map<BlockState, Identifier> blockTemplateMap = new HashMap<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(literal("minotaur")
                .then(literal("define")
                    .then(argument("pos", BlockPosArgumentType.blockPos())
                        .then(argument("template", StringArgumentType.string())
                            .executes(this::executeDefine))))
                .then(literal("scan")
                    .then(argument("pos1", BlockPosArgumentType.blockPos())
                        .then(argument("pos2", BlockPosArgumentType.blockPos())
                            .executes(this::executeScan))))
                .then(literal("layer")
                    .then(argument("pos1", BlockPosArgumentType.blockPos())
                        .then(argument("pos2", BlockPosArgumentType.blockPos())
                            .then(argument("targetPos", BlockPosArgumentType.blockPos())
                                .then(argument("offset", IntegerArgumentType.integer(1))
                                    .executes(this::executeLayer)))))));
        });
    }

    private int executeDefine(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        BlockPos pos = BlockPosArgumentType.getBlockPos(context, "pos");
        String templateString = StringArgumentType.getString(context, "template");
        Identifier templateId = Identifier.tryParse(templateString);

        if (templateId == null) {
            source.sendError(Text.literal("Invalid template identifier: " + templateString));
            return 0;
        }

        ServerWorld world = source.getWorld();
        BlockState blockState = world.getBlockState(pos);

        blockTemplateMap.put(blockState, templateId);

        source.sendFeedback(() -> Text.literal("Mapped block " + blockState + " to template " + templateId), false);
        return 1;
    }

    private int executeScan(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        BlockPos pos1 = BlockPosArgumentType.getBlockPos(context, "pos1");
        BlockPos pos2 = BlockPosArgumentType.getBlockPos(context, "pos2");

        ServerWorld world = source.getWorld();

        // Calculate the bounding box
        BlockBox box = BlockBox.create(pos1, pos2);
        int minX = box.getMinX();
        int minY = box.getMinY();
        int minZ = box.getMinZ();
        int maxX = box.getMaxX();
        int maxY = box.getMaxY();
        int maxZ = box.getMaxZ();

        // Verify it's a 1-wide vertical pillar
        if ((maxX - minX) != 0 || (maxZ - minZ) != 0) {
            source.sendError(Text.literal("Range must be a 1-wide vertical pillar (same X and Z coordinates)"));
            return 0;
        }

        int mappedCount = 0;

        // Scan each block in the pillar
        for (int y = minY; y <= maxY; y++) {
            BlockPos pillarPos = new BlockPos(minX, y, minZ);
            BlockState blockState = world.getBlockState(pillarPos);

            // Check for command block to the east (+X direction)
            BlockPos commandBlockPos = pillarPos.east();
            BlockEntity blockEntity = world.getBlockEntity(commandBlockPos);

            if (blockEntity instanceof CommandBlockBlockEntity commandBlock) {
                String command = commandBlock.getCommandExecutor().getCommand();

                // Parse the command to extract template name
                // Expected format: /place template <template_name> <offset>
                String templateName = parseTemplateFromCommand(command);

                if (templateName != null) {
                    Identifier templateId = Identifier.tryParse(templateName);
                    if (templateId != null) {
                        blockTemplateMap.put(blockState, templateId);
                        mappedCount++;
                        source.sendFeedback(() -> Text.literal("Mapped " + blockState + " to " + templateId), false);
                    } else {
                        source.sendError(Text.literal("Invalid template identifier at Y=" + y + ": " + templateName));
                    }
                } else {
                    source.sendError(Text.literal("Could not parse command at Y=" + y + ": " + command));
                }
            }
        }

        final int finalMappedCount = mappedCount;
        source.sendFeedback(() -> Text.literal("Scanned pillar and mapped " + finalMappedCount + " blocks"), false);
        return mappedCount;
    }

    private String parseTemplateFromCommand(String command) {
        // Expected format: /place template <template_name> <offset>
        // or: place template <template_name> <offset>
        String trimmed = command.trim();

        // Remove leading slash if present
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }

        // Split by spaces
        String[] parts = trimmed.split("\\s+");

        // Check if it's a place template command
        if (parts.length >= 3 && parts[0].equals("place") && parts[1].equals("template")) {
            return parts[2];
        }

        return null;
    }

    private int executeLayer(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        BlockPos pos1 = BlockPosArgumentType.getBlockPos(context, "pos1");
        BlockPos pos2 = BlockPosArgumentType.getBlockPos(context, "pos2");
        BlockPos targetPos = BlockPosArgumentType.getBlockPos(context, "targetPos");
        int offset = IntegerArgumentType.getInteger(context, "offset");

        ServerWorld world = source.getWorld();
        StructureTemplateManager templateManager = world.getStructureTemplateManager();

        // Calculate the bounding box
        BlockBox box = BlockBox.create(pos1, pos2);
        int minX = box.getMinX();
        int minY = box.getMinY();
        int minZ = box.getMinZ();
        int maxX = box.getMaxX();
        int maxY = box.getMaxY();
        int maxZ = box.getMaxZ();

        int placedCount = 0;

        // Iterate through the source area
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos sourcePos = new BlockPos(x, y, z);
                    BlockState blockState = world.getBlockState(sourcePos);

                    // Check if this block state has a mapping
                    Identifier templateId = blockTemplateMap.get(blockState);
                    if (templateId != null) {
                        // Calculate target position relative to the first coordinate
                        int relX = (x - minX) * offset;
                        int relY = (y - minY) * offset;
                        int relZ = (z - minZ) * offset;

                        BlockPos placePos = targetPos.add(relX, relY, relZ);

                        // Load and place the structure
                        Optional<StructureTemplate> templateOpt = templateManager.getTemplate(templateId);
                        if (templateOpt.isPresent()) {
                            StructureTemplate template = templateOpt.get();
                            StructurePlacementData placementData = new StructurePlacementData();

                            template.place(world, placePos, placePos, placementData, world.getRandom(), 2);
                            placedCount++;
                        } else {
                            source.sendError(Text.literal("Template not found: " + templateId));
                        }
                    }
                }
            }
        }

        final int finalPlacedCount = placedCount;
        source.sendFeedback(() -> Text.literal("Placed " + finalPlacedCount + " structures"), false);
        return placedCount;
    }
}
