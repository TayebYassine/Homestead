package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs war}) that manages wars between lands: declare, surrender, or inspect the
 * current war.
 */
public final class WarSubCmd extends SubCommandBuilder {

    /* Creates the war subcommand. */
    public WarSubCmd() {
        super("war");
        setLandPermission("homestead.actions.lands.war");
        setUsages(List.of("/hs war [action] (params)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) {
            Messages.send(player, "commands.war.feature_disabled");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.war.missing_arguments", getUsages());
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.war.economy_disabled");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        return switch (args[0]) {
            case "declare" -> declareWar(player, args);
            case "declare-ownership" -> declareOwnershipWar(player, args);
            case "surrender" -> surrender(player);
            case "info" -> warInfo(player);
            default -> true;
        };
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();

        if (args.length == 2 && (args[0].equalsIgnoreCase("declare") || args[0].equalsIgnoreCase("declare-ownership"))) {
            suggestions.addAll(LandManager.getAll().stream().map(Land::getName).toList());
        }

        return suggestions;
    }

    /* Declares the war. */
    private boolean declareWar(Player player, String[] args) {
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.war.no_selected_land");
            return true;
        }

        if (WarManager.isLandInWar(land.getUniqueId())) {
            Messages.send(player, "commands.war.already_in_war");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.war.missing_arguments", "/hs war declare [target] [prize] (war name)");
            return true;
        }

        final Land targetLand = LandManager.findLand(args[1]);

        if (targetLand == null) {
            Messages.send(player, "commands.war.invalid_land_name");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.war.only_owner_can_declare");
            return true;
        }

        if (land.getUniqueId() == targetLand.getUniqueId()
                || land.isOwner(targetLand.getOwnerId())) {
            Messages.send(player, "commands.war.cannot_declare_on_self");
            return true;
        }

        if (!(land.isWorldFlagSet(WorldFlag.WARS.getBitmask()) && targetLand.isWorldFlagSet(WorldFlag.WARS.getBitmask()))) {
            Messages.send(player, "commands.war.peace_flag_denied");
            return true;
        }

        if (WarManager.isLandInWar(targetLand.getUniqueId())) {
            Messages.send(player, "commands.war.other_land_in_war");
            return true;
        }

        final String prizeInput = args[2];

        if (!NumberUtility.isValidDouble(prizeInput) || Double.parseDouble(prizeInput) > Integer.MAX_VALUE) {
            Messages.send(player, "commands.war.invalid_prize");
            return true;
        }

        final double prize = Double.parseDouble(prizeInput);

        final double minPrize = Resources.<LandsFile>get(ResourceType.Lands).getMinWarPrize();
        final double maxPrize = Resources.<LandsFile>get(ResourceType.Lands).getMaxWarPrize();

        if (prize < minPrize || prize > maxPrize) {
            Messages.send(player, "commands.war.prize_out_of_range", Formatter.getBalance(minPrize), Formatter.getBalance(maxPrize));
            return true;
        }

        if (!(targetLand.getBank() >= prize && land.getBank() >= prize)) {
            Messages.send(player, "commands.war.insufficient_funds");
            return true;
        }

        String name = String.join(" ", Arrays.asList(args).subList(3, args.length));

        if (name.isEmpty()) {
            name = "War";
        }

        if (name.length() > 128 || ColorTranslator.containsMiniMessageTag(name)) {
            Messages.send(player, "commands.war.invalid_war_name");
            return true;
        }

        final War war = WarManager.declareWar(name, prize, land, targetLand);

        WarManager.broadcastDeclarationOfWar(war);

        return true;
    }

    /* Declares the ownership war. */
    private boolean declareOwnershipWar(Player player, String[] args) {
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.war.no_selected_land");
            return true;
        }

        if (WarManager.isLandInWar(land.getUniqueId())) {
            Messages.send(player, "commands.war.already_in_war");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.war.missing_arguments", "/hs war declare-ownership [target] [kills-to-win] [timeout-minutes] (war name)");
            return true;
        }

        final Land targetLand = LandManager.findLand(args[1]);

        if (targetLand == null) {
            Messages.send(player, "commands.war.invalid_land_name");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.war.only_owner_can_declare");
            return true;
        }

        if (land.getUniqueId() == targetLand.getUniqueId()
                || land.isOwner(targetLand.getOwnerId())) {
            Messages.send(player, "commands.war.cannot_declare_on_self");
            return true;
        }

        if (!(land.isWorldFlagSet(WorldFlag.WARS.getBitmask()) && targetLand.isWorldFlagSet(WorldFlag.WARS.getBitmask()))) {
            Messages.send(player, "commands.war.peace_flag_denied");
            return true;
        }

        if (WarManager.isLandInWar(targetLand.getUniqueId())) {
            Messages.send(player, "commands.war.other_land_in_war");
            return true;
        }

        if (!NumberUtility.isValidInteger(args[2]) || Integer.parseInt(args[2]) <= 0) {
            Messages.send(player, "commands.war.invalid_kills_to_win");
            return true;
        }

        final int killsToWin = Integer.parseInt(args[2]);

        if (!NumberUtility.isValidInteger(args[3]) || Integer.parseInt(args[3]) < 0) {
            Messages.send(player, "commands.war.invalid_timeout");
            return true;
        }

        final int timeoutMinutes = Integer.parseInt(args[3]);

        String name = String.join(" ", Arrays.asList(args).subList(4, args.length));

        if (name.isEmpty()) {
            name = "Ownership War";
        }

        if (name.length() > 128 || ColorTranslator.containsMiniMessageTag(name)) {
            Messages.send(player, "commands.war.invalid_war_name");
            return true;
        }

        final War war = WarManager.declareOwnershipWar(name, land, targetLand, killsToWin, timeoutMinutes);

        WarManager.broadcastDeclarationOfWar(war);

        return true;
    }

    /* Surrenders the war. */
    private boolean surrender(Player player) {
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.war.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        War war = WarManager.findWarByLand(land.getUniqueId());

        if (war == null) {
            Messages.send(player, "commands.war.not_in_war");
            return true;
        }

        final List<OfflinePlayer> warMembers = List.copyOf(WarManager.getMembersOfWar(war.getUniqueId()));

        war = WarManager.removeLandFromWar(land.getUniqueId());

        if (war != null) {
            final Land winner = war.getWinner();

            if (winner != null) {
                WarManager.payPrize(war, land, winner);

                final Player owner = getOnlineOwner(winner);

                if (owner != null) {
                    Messages.send(owner, "common.war_player_winner");

                    Cooldown.startCooldown(owner, Cooldown.Type.WAR_FLAG_DISABLED);
                }
            }

            final Player owner = getOnlineOwner(land);

            if (owner != null) {
                Cooldown.startCooldown(owner, Cooldown.Type.WAR_FLAG_DISABLED);
            }

            WarManager.tellPlayersWarEnded(warMembers, winner);

            WarManager.endWar(war.getUniqueId());
        }

        Messages.send(player, "commands.war.surrendered");

        return true;
    }

    /* Shows information about a war. */
    private boolean warInfo(Player player) {
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.war.no_selected_land");
            return true;
        }

        final War war = WarManager.findWarByLand(land.getUniqueId());

        if (war == null) {
            Messages.send(player, "commands.war.not_in_war");
            return true;
        }

        Messages.send(player, "commands.war.war_info", Formatter.getLandsOfWar(war), Formatter.getBalance(war.getPrize()));

        return true;
    }

    /* Returns the online owner. */
    private Player getOnlineOwner(Land land) {
        final OfflinePlayer offlineOwner = land.getOwner();

        return offlineOwner != null && offlineOwner.isOnline() ? offlineOwner.getPlayer() : null;
    }
}
