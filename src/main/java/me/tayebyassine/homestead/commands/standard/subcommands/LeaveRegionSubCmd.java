package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftRegionEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs leave}) that lets a member leave the current region.
 */
public final class LeaveRegionSubCmd extends SubCommandBuilder {

    /* Creates the leave region subcommand. */
    public LeaveRegionSubCmd() {
        super("leave");
        setRegionPermission();
        setUsage("/hs leave [confirm]");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.leave.0");
            return true;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.leave.1");
            return true;
        }

        if (region.isOwner(player)) {
            Messages.send(player, "commands.leave.3");
            return true;
        }

        if (!MemberManager.isMemberOfRegion(region, player)) {
            Messages.send(player, "commands.leave.2");
            return true;
        }

        if (!args[0].equalsIgnoreCase("confirm")) {
            Messages.send(player, "commands.leave.0");
            return true;
        }

        MemberManager.removeMemberFromRegion(player, region);

        LogManager.addLog(region, player, LogManager.PredefinedLog.UNTRUST_PLAYER, player.getName());

        Messages.send(player, "commands.leave.4", region.getName());

        TargetRegionSession.randomizeRegion(player);

        Homestead.callEvent(new PlayerLeftRegionEvent(region, player));

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.add("confirm");
        }

        return suggestions;
    }
}



