package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs auto}) that toggles automatic chunk claiming while walking.
 */
public final class AutoSubCmd extends SubCommandBuilder {

    /* Creates the auto subcommand. */
    public AutoSubCmd() {
        super("auto");
        setLandPermission(
                "homestead.actions.lands.create",
                "homestead.actions.lands.chunks.claim"
        );
        setUsages(List.of("/hs auto"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.auto.2");
            return true;
        }

        if (AutoClaimSession.hasSession(player)) {
            AutoClaimSession.removeSession(player);

            Messages.send(player, "commands.auto.1");
        } else {
            AutoClaimSession.newSession(player);

            Messages.send(player, "commands.auto.0", land.getName());
        }

        return true;
    }
}



