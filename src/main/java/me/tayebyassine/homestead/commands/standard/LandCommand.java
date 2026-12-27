package me.tayebyassine.homestead.commands.standard;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.standard.subcommands.*;
import me.tayebyassine.homestead.gui.menus.land.AllLandsMenu;
import me.tayebyassine.homestead.utility.java.StringSimilarity;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Main player command ({@code /land}, {@code /rg}, {@code /hs}, {@code /homestead}) exposing every
 * land management sub-command.
 */
public final class LandCommand extends CommandBuilder {

    /* Creates a new LandCommand instance. */
    public LandCommand() {
        super("land", "rg", "hs", "homestead");
        setPermission("homestead.commands.land");
        setUsages(List.of("/land [sub-command]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);

        registerSubCommand(new CreateLandSubCmd());
        registerSubCommand(new DeleteLandSubCmd());
        registerSubCommand(new SetLandSubCmd());
        registerSubCommand(new RenameLandSubCmd());
        registerSubCommand(new BordersSubCmd());
        registerSubCommand(new BanPlayerSubCmd());
        registerSubCommand(new UnbanPlayerSubCmd());
        registerSubCommand(new TrustPlayerSubCmd());
        registerSubCommand(new UntrustPlayerSubCmd());
        registerSubCommand(new FlagsSubCmd());
        registerSubCommand(new AcceptInviteSubCmd());
        registerSubCommand(new DenyInviteSubCmd());
        registerSubCommand(new VisitLandSubCmd());
        registerSubCommand(new SubsetAreasSubCmd());
        registerSubCommand(new RentSubCmd());
        registerSubCommand(new DepositBankSubCmd());
        registerSubCommand(new WithdrawBankSubCmd());
        registerSubCommand(new MenuSubCmd());
        registerSubCommand(new PlayerInfoSubCmd());
        registerSubCommand(new HomeSubCmd());
        registerSubCommand(new LandInfoSubCmd());
        registerSubCommand(new BanlistSubCmd());
        registerSubCommand(new MembersSubCmd());
        registerSubCommand(new ClaimlistSubCmd());
        registerSubCommand(new HelpSubCmd());
        registerSubCommand(new LogsSubCmd());
        registerSubCommand(new RateLandSubCmd());
        registerSubCommand(new TopLandsSubCmd());
        registerSubCommand(new AutoSubCmd());
        registerSubCommand(new KickPlayerSubCmd());
        registerSubCommand(new WarSubCmd());
        registerSubCommand(new ChatSubCmd());
        registerSubCommand(new MailSubCmd());
        registerSubCommand(new BalanceSubCmd());
        registerSubCommand(new RewardsSubCmd());
        registerSubCommand(new MergeLandSubCmd());
        registerSubCommand(new MergeAcceptLandSubCmd());
        registerSubCommand(new LevelsSubCmd());
        registerSubCommand(new LeaveLandSubCmd());
        registerSubCommand(new FlySubCmd());
        registerSubCommand(new StorageSubCmd());
        registerSubCommand(new SetTimeSubCmd());
        registerSubCommand(new SetWeatherSubCmd());
        registerSubCommand(new SetDescriptionSubCmd());
        registerSubCommand(new SetDisplayNameSubCmd());
        registerSubCommand(new SetMapColorSubCmd());
        registerSubCommand(new SetMapIconSubCmd());
        registerSubCommand(new SetMemberTaxSubCmd());
        registerSubCommand(new SetSpawnSubCmd());
        registerSubCommand(new GroupsSubCmd());
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length == 0) {
            new AllLandsMenu(player);
            return true;
        }

        final String attempted = args[0].toLowerCase();
        final String similarity = String.join(", ",
                StringSimilarity.find(getSubCommandNames(), attempted)
        );

        Messages.send(player, "commands.homestead.subcommand_not_found", similarity);

        return true;
    }
}



