package me.tayebyassine.homestead.commands.operator.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin sub-command ({@code /hsadmin unclaim}) that forcefully unclaims a square area of chunks from
 * any land, centered on the player's position or on given chunk coordinates.
 */
public final class UnclaimSubCmd extends SubCommandBuilder {

    private static final int MAX_RADIUS = 20;

    /* Creates the unclaim subcommand. */
    public UnclaimSubCmd() {
        super("unclaim");
        setAdminPermission();
        setUsages(List.of("/hsadmin unclaim [land] [location] [radius]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 2) {
            Messages.send(player, "commands.op_unclaim.missing_arguments", getUsages());
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.op_unclaim.land_not_found");
            return true;
        }

        if (land.isArea()) {
            Messages.send(player, "commands.op_unclaim.chunk_lands_only");
            return true;
        }

        final World world;
        final int centreChunkX;
        final int centreChunkZ;
        int radius = 1;

        if (args[1].equalsIgnoreCase("here")) {
            final Location loc = player.getLocation();
            world = loc.getWorld();
            centreChunkX = loc.getChunk().getX();
            centreChunkZ = loc.getChunk().getZ();

            if (args.length >= 3) {
                final Integer parsedRadius = parseRadius(player, args[2]);
                if (parsedRadius == null) {
                    return true;
                }
                radius = parsedRadius;
            }
        } else {
            if (args.length < 3) {
                Messages.send(player, "commands.op_unclaim.missing_arguments", getUsages());
                return true;
            }

            world = player.getWorld();

            try {
                centreChunkX = Integer.parseInt(args[1]);
                centreChunkZ = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                Messages.send(player, "commands.op_unclaim.invalid_integer");
                return true;
            }

            if (args.length >= 4) {
                final Integer parsedRadius = parseRadius(player, args[3]);
                if (parsedRadius == null) {
                    return true;
                }
                radius = parsedRadius;
            }
        }

        if (world == null) {
            Messages.send(player, "commands.op_unclaim.world_not_found");
            return true;
        }

        final List<Chunk> toUnclaim = new ArrayList<>();
        final int minCX = centreChunkX - (radius - 1);
        final int maxCX = centreChunkX + (radius - 1);
        final int minCZ = centreChunkZ - (radius - 1);
        final int maxCZ = centreChunkZ + (radius - 1);

        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    continue;
                }

                final Chunk chunk = world.getChunkAt(cx, cz);
                final Land landOwnsChunk = ChunkManager.getLandOwnsTheChunk(chunk);

                if (landOwnsChunk != null && landOwnsChunk.getUniqueId() == land.getUniqueId()) {
                    toUnclaim.add(chunk);
                }
            }
        }

        if (toUnclaim.isEmpty()) {
            Messages.send(player, "commands.op_unclaim.no_chunks_to_unclaim");
            return true;
        }

        for (Chunk chunk : toUnclaim) {
            try {
                ChunkManager.forceUnclaimChunk(land, chunk);
            } catch (ChunkException ignored) {
            }
        }

        Messages.send(player, "commands.op_unclaim.done");

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        } else if (args.length == 2) {
            suggestions.add("here");
            suggestions.add(String.valueOf(player.getLocation().getChunk().getX()));
        } else if (args.length == 3 && !args[1].equalsIgnoreCase("here")) {
            suggestions.add(String.valueOf(player.getLocation().getChunk().getZ()));
        } else if ((args.length == 3 && args[1].equalsIgnoreCase("here")) || args.length == 4) {
            for (int i = 1; i < 6; i++) {
                suggestions.add(String.valueOf(i));
            }
        }

        return suggestions;
    }

    /* Parses the radius. */
    private Integer parseRadius(Player player, String input) {
        final int radius;

        try {
            radius = Integer.parseInt(input);
        } catch (NumberFormatException e) {
            Messages.send(player, "commands.op_unclaim.invalid_integer");
            return null;
        }

        if (radius < 1 || radius > MAX_RADIUS) {
            Messages.send(player, "commands.op_unclaim.out_of_range");
            return null;
        }

        return radius;
    }
}





