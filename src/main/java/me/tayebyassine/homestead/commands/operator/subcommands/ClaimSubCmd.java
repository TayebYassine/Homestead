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
 * Admin sub-command ({@code /hsadmin claim}) that claims a square area of chunks for any land,
 * centered on the player's position or on given chunk coordinates.
 */
public final class ClaimSubCmd extends SubCommandBuilder {

    private static final int MAX_RADIUS = 20;

    /* Creates the claim subcommand. */
    public ClaimSubCmd() {
        super("claim");
        setAdminPermission();
        setUsages(List.of("/hsadmin claim [land] [location] [radius]"));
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
            Messages.send(player, "commands.op_claim.missing_arguments", getUsages());
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.op_claim.land_not_found");
            return true;
        }

        if (land.isArea()) {
            Messages.send(player, "commands.op_claim.chunk_lands_only");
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
                Messages.send(player, "commands.op_claim.missing_arguments", getUsages());
                return true;
            }

            world = player.getWorld();

            try {
                centreChunkX = Integer.parseInt(args[1]);
                centreChunkZ = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                Messages.send(player, "commands.op_claim.invalid_integer");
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
            Messages.send(player, "commands.op_claim.world_not_found");
            return true;
        }

        final List<Chunk> toClaim = new ArrayList<>();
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

                if (!ChunkManager.isChunkClaimed(chunk)) {
                    toClaim.add(chunk);
                }
            }
        }

        if (toClaim.isEmpty()) {
            Messages.send(player, "commands.op_claim.no_chunks_to_claim");
            return true;
        }

        ChunkException lastError = null;
        int claimedCount = 0;

        for (Chunk chunk : toClaim) {
            try {
                ChunkManager.claimChunk(land, chunk);
                claimedCount++;
            } catch (ChunkException e) {
                lastError = e;
            }
        }

        if (lastError != null) {
            Messages.send(player, lastError.getClaimMessage(toClaim.size() == 1));
        }

        if (claimedCount > 0) {
            Messages.send(player, "commands.op_claim.done");
        }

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
            Messages.send(player, "commands.op_claim.invalid_integer");
            return null;
        }

        if (radius < 1 || radius > MAX_RADIUS) {
            Messages.send(player, "commands.op_claim.out_of_range");
            return null;
        }

        return radius;
    }
}





