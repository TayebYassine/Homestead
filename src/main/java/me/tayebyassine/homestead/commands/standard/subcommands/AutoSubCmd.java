package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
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
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Homestead.CLAIM_TYPE != LandType.CHUNK) {
            Messages.send(player, "commands.auto.claim_type_incompatible");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.auto.no_selected_land");
            return true;
        }

        if (AutoClaimSession.has(player)) {
            AutoClaimSession.remove(player);

            Messages.send(player, "commands.auto.auto_claim_disabled");
        } else {
            AutoClaimSession.set(player);

            Messages.send(player, "commands.auto.auto_claim_enabled", land.getName());
        }

        return true;
    }
}
