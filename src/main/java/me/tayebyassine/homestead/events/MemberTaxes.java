package me.tayebyassine.homestead.events;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.economy.TaxesUtility;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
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
        RegionPass.run(MemberTaxes::pass);
    }

    /* Runs one pass over all members. */
    private static void pass() {
        for (Land region : RegionManager.getAll()) {
            if (!Database.acceptsChanges()) {
                return;
            }

            double amountToPay = region.getTaxes();

            if (amountToPay <= 0) {
                continue;
            }

            for (LandMember member : MemberManager.getMembersOfRegion(region)) {
                if (member.getTaxesAt() == 0) {
                    member.setTaxesAt(TaxesUtility.getNewTaxesAt());

                    continue;
                }

                if (System.currentTimeMillis() >= member.getTaxesAt()) {
                    OfflinePlayer targetPlayer = member.getPlayer();

                    if (targetPlayer == null) {
                        continue;
                    }

                    if (PlayerBank.get(targetPlayer) >= amountToPay && PlayerBank.withdraw(targetPlayer, amountToPay)) {
                        // The region is being deleted.
                        if (!region.addToBank(amountToPay, Double.POSITIVE_INFINITY)) {
                            OwedMoney.pay(targetPlayer.getUniqueId(), amountToPay);
                            break;
                        }

                        member.setTaxesAt(TaxesUtility.getNewTaxesAt());

                        if (targetPlayer.isOnline()) {
                            Player targetPlayerOnline = (Player) targetPlayer;

                            Placeholder placeholder = new Placeholder()
                                    .add("{amount}", Formatter.getBalance(amountToPay))
                                    .add("{region}", region.getName())
                                    .add("{balance}", Formatter.getBalance(PlayerBank.get(targetPlayer)));

                            Messages.send(targetPlayerOnline, "common.member_tax_success", placeholder);
                        }
                    } else {
                        MemberManager.removeMemberFromRegion(targetPlayer, region);

                        if (targetPlayer.isOnline()) {
                            Player targetPlayerOnline = (Player) targetPlayer;

                            Messages.send(targetPlayerOnline, "common.member_tax_error_cannot_pay", region.getName());
                        }

                        LogManager.addLog(region, null, LogManager.PredefinedLog.UNTRUST_PLAYER, targetPlayer.getName());
                    }
                }
            }
        }
    }
}
