package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.economy.TaxesUtility;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/* Periodic task that charges member taxes. */
public final class MemberTaxes {
    private MemberTaxes() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Trigger event for: Member Taxes.
     */
    public static void trigger() {
        LandPass.run(MemberTaxes::pass);
    }

    /* Runs one pass over all members. */
    private static void pass() {
        for (Land land : LandManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            final double amountToPay = land.getTaxes();

            if (amountToPay <= 0) {
                continue;
            }

            for (Member member : MemberManager.getMembersOfLand(land)) {
                if (member.getTaxesAt() == 0) {
                    member.setTaxesAt(TaxesUtility.getNewTaxesAt());

                    continue;
                }

                if (System.currentTimeMillis() >= member.getTaxesAt()) {
                    final OfflinePlayer targetPlayer = member.getPlayer();

                    if (targetPlayer == null) {
                        continue;
                    }

                    if (PlayerBank.get(targetPlayer) >= amountToPay && PlayerBank.withdraw(targetPlayer, amountToPay)) {
                        // The land is being deleted.
                        if (!land.addToBank(amountToPay, Double.POSITIVE_INFINITY)) {
                            OwedMoney.pay(targetPlayer.getUniqueId(), amountToPay);
                            break;
                        }

                        member.setTaxesAt(TaxesUtility.getNewTaxesAt());

                        if (targetPlayer.isOnline()) {
                            final Player targetPlayerOnline = (Player) targetPlayer;

                            final Placeholder placeholder = new Placeholder()
                                    .add("{amount}", Formatter.getBalance(amountToPay))
                                    .add("{land}", land.getName())
                                    .add("{balance}", Formatter.getBalance(PlayerBank.get(targetPlayer)));

                            Messages.send(targetPlayerOnline, "common.member_tax_success", placeholder);
                        }
                    } else {
                        MemberManager.removeMemberFromLand(targetPlayer, land);

                        if (targetPlayer.isOnline()) {
                            final Player targetPlayerOnline = (Player) targetPlayer;

                            Messages.send(targetPlayerOnline, "common.member_tax_error_cannot_pay", land.getName());
                        }

                        LogManager.addLog(land, null, LogManager.PredefinedLog.UNTRUST_PLAYER, targetPlayer.getName());
                    }
                }
            }
        }
    }
}
