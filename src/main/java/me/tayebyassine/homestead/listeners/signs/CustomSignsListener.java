package me.tayebyassine.homestead.listeners.signs;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandOwnerUpdateEvent;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.menus.rent.RentConfirmationMenu;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.jetbrains.annotations.Nullable;

/**
 * Handles Homestead's custom signs: {@code [Welcome]}, {@code [Rent]} and {@code [HSell]}.
 */
public final class CustomSignsListener implements Listener {

    private static final boolean ADVENTURE_SUPPORTED = PlatformBridge.isAdventureClassPresent();
    private static final long MS_PER_WEEK = 7L * 24 * 60 * 60 * 1000;

    /**
     * On a rent or sell sign: the owner this listener wrote it for.
     */
    private static final NamespacedKey WRITTEN_FOR = new NamespacedKey("homestead", "sign_written_for");

    private final SignFormatter welcomeFormatter = (event, player, land) -> {
        if (!isWelcomeSignsEnabled()) {
            Messages.send(player, "signs.0");
            return true;
        }
        if (hasContentInLines(event, 2, 3)) {
            Messages.send(player, "signs.1");
            return true;
        }
        formatSignLines(event,
                colored("[Welcome]", ChatColor.GREEN, "<green>"),
                colored(land.getName(), ChatColor.DARK_GREEN, "<dark_green>"),
                "", ""
        );
        land.setWelcomeSign(new SeLocation(event.getBlock().getLocation()));
        return false;
    };
    private final SignFormatter rentFormatter = (event, player, land) -> {
        if (!isFeatureEnabled("renting.enabled")) {
            Messages.send(player, "signs.0");
            return true;
        }

        formatSignLines(event,
                colored("[Rent]", ChatColor.GREEN, "<green>"),
                colored(land.getName(), ChatColor.DARK_GREEN, "<dark_green>")
        );
        return false;
    };
    private final SignFormatter sellFormatter = (event, player, land) -> {
        if (!isFeatureEnabled("selling.enabled")) {
            Messages.send(player, "signs.0");
            return true;
        }

        final PriceValidation price = validatePriceSell(event, player);
        if (price == null) return true;

        if (hasContentInLines(event, 3)) {
            Messages.send(player, "signs.1");
            return true;
        }

        formatSignLines(event,
                colored("[HSell]", ChatColor.GREEN, "<green>"),
                colored(land.getName(), ChatColor.DARK_GREEN, "<dark_green>"),
                colored(Formatter.getBalance(price.value()), ChatColor.RED, "<red>"),
                ""
        );
        return false;
    };

    /* Returns the colored text. */
    private static String colored(String text, ChatColor legacy, String adventure) {
        return (ADVENTURE_SUPPORTED ? adventure : legacy) + text;
    }

    /* Formats the sign lines. */
    private static void formatSignLines(SignChangeEvent event, String... lines) {
        for (int i = 0; i < lines.length && i < 4; i++) {
            PlatformBridge.get().setSignLine(event, i, lines[i]);
        }
    }

    /* Checks whether the sign lines have content. */
    private static boolean hasContentInLines(SignChangeEvent event, int... indices) {
        for (int index : indices) {
            if (!getEventLine(event, index).trim().isEmpty()) return true;
        }
        return false;
    }

    /* Returns the event line. */
    private static String getEventLine(SignChangeEvent event, int index) {
        return event.getLine(index) != null ? event.getLine(index) : "";
    }

    /* Returns the sign line. */
    private static String getSignLine(Sign sign, int index) {
        final String line = sign.getLine(index);
        return ChatColor.stripColor(line != null ? line : "");
    }

    /* Returns the plain text. */
    private static String plain(String line) {
        return ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', line));
    }

    /* Stores the owner on the sign. */
    private static void mark(SignChangeEvent event, Player owner) {
        if (event.getSide() != Side.FRONT || !(event.getBlock().getState() instanceof Sign sign)) return;

        if (owner != null) {
            sign.getPersistentDataContainer().set(WRITTEN_FOR, PersistentDataType.STRING, owner.getUniqueId().toString());
        } else if (sign.getPersistentDataContainer().has(WRITTEN_FOR, PersistentDataType.STRING)) {
            sign.getPersistentDataContainer().remove(WRITTEN_FOR);
        } else {
            return;
        }

        sign.update();
    }

    /**
     * Returns the land a rent or sell sign speaks for: the one it stands in, if the sign names it and
     * was written for its owner.
     *
     * @param sign Sign to inspect.
     * @return Land a rent or sell sign speaks for: the one it stands in, if the sign names it and was written for its owner.
     */
    private static Land findLandOfSign(Sign sign) {
        final Land land = ChunkManager.getLandOwnsTheChunk(sign.getBlock().getChunk());
        final String writtenFor = sign.getPersistentDataContainer().get(WRITTEN_FOR, PersistentDataType.STRING);

        if (land == null || LandManager.findLand(getSignLine(sign, 1)) != land
                || !land.getOwnerId().toString().equals(writtenFor)) {
            return null;
        }

        return land;
    }

    /* Returns the lands config. */
    private static LandsFile getLandsConfig() {
        return Resources.get(ResourceType.Lands);
    }

    /* Checks whether welcome signs are enabled. */
    @Nullable
    private static boolean isWelcomeSignsEnabled() {
        return getLandsConfig().isWelcomeSignEnabled();
    }

    /* Checks whether the feature is enabled. */
    private static boolean isFeatureEnabled(String path) {
        return getLandsConfig().getBoolean(path);
    }

    /* Finds the land of the welcome sign. */
    @Nullable
    private static Land findLandOfWelcomeSign(Block block) {
        if (!block.getType().name().toLowerCase().contains("sign")) return null;

        final Land land = ChunkManager.getLandOwnsTheChunk(block.getChunk());
        if (land == null) return null;

        return block.getState() instanceof Sign sign
                && getSignLine(sign, 0).equalsIgnoreCase("[Welcome]") ? land : null;
    }

    /* Handles the sign change event. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        final SignType type = SignType.fromString(plain(getEventLine(event, 0)));
        if (type == null) return;

        final Player player = event.getPlayer();
        if (Database.refusesChanges(player)) {
            event.setCancelled(true);
            return;
        }

        final Land land = validateOwnerLand(player, event.getBlock().getChunk());
        if (land == null) {
            event.getBlock().breakNaturally();
            return;
        }

        final boolean shouldBreak = switch (type) {
            case WELCOME -> welcomeFormatter.validateAndFormat(event, player, land);
            case RENT -> rentFormatter.validateAndFormat(event, player, land);
            case SELL -> sellFormatter.validateAndFormat(event, player, land);
        };

        if (shouldBreak) {
            event.getBlock().breakNaturally();
        } else {
            mark(event, type == SignType.WELCOME ? null : player);
            Messages.send(player, "signs.7");
        }
    }

    /* Handles the other sign change event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOtherSignChange(SignChangeEvent event) {
        final Land land = ChunkManager.getLandOwnsTheChunk(event.getBlock().getChunk());

        if (SignType.fromString(plain(getEventLine(event, 0))) == null
                || land == null || !land.isOwner(event.getPlayer())) {
            mark(event, null);
        }
    }

    /* Handles the player right click sign event. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerRightClickSign(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        final Block clickedBlock = event.getClickedBlock();
        if (!(clickedBlock.getState() instanceof Sign sign)) return;

        final SignType type = SignType.fromString(getSignLine(sign, 0));
        if (type == null) return;

        event.setCancelled(true);
        final Player player = event.getPlayer();

        if (type != SignType.WELCOME && Database.refusesChanges(player)) return;

        switch (type) {
            case WELCOME -> {
                if (isWelcomeSignsEnabled()) Messages.send(player, "signs.3");
            }
            case RENT -> {
                if (isFeatureEnabled("renting.enabled")) handleRentInteraction(player, sign, clickedBlock);
            }
            case SELL -> {
                if (isFeatureEnabled("selling.enabled")) handleSellInteraction(player, sign, clickedBlock);
            }
        }
    }

    /* Checks whether the sign may be broken. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void beforeSignBreak(BlockBreakEvent event) {
        if (findLandOfWelcomeSign(event.getBlock()) != null && Database.refusesChanges(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /* Handles the sign break event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSignBreak(BlockBreakEvent event) {
        final Land land = findLandOfWelcomeSign(event.getBlock());
        if (land != null) land.setWelcomeSign(null);
    }

    /* Handles the rent interaction action. */
    private void handleRentInteraction(Player player, Sign sign, Block signBlock) {
        try {
            final Land land = findLandOfSign(sign);
            if (!canRent(player, land)) return;

            SeRent existingRent = land.getRent();
            final SubsetArea subsetArea = SubsetAreaManager.findSubsetAreaHasLocationInside(signBlock.getLocation());
            if (subsetArea != null) {
                existingRent = subsetArea.getRent();
            }

            if (existingRent.hasRenter()) {
                Messages.send(player, "signs.17");
                return;
            }

            new RentConfirmationMenu(player, land, subsetArea, existingRent);
        } catch (NumberFormatException e) {
            Messages.send(player, "signs.5");
        }
    }

    /* Handles the sell interaction action. */
    private void handleSellInteraction(Player player, Sign sign, Block signBlock) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_TRANSFER_OWNERSHIP)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        try {
            final double price = parseFormattedPrice(getSignLine(sign, 2));

            final Land land = findLandOfSign(sign);
            if (!canPurchase(player, land)) return;

            if (price > PlayerBank.get(player)) {
                Messages.send(player, "signs.6");
                return;
            }

            executePurchase(player, land, price, sign);

        } catch (NumberFormatException e) {
            Messages.send(player, "signs.5");
        }
    }

    /* Runs the purchase command. */
    private void executePurchase(Player player, Land land, double price, Sign sign) {
        Cooldown.startCooldown(player, Cooldown.Type.LAND_TRANSFER_OWNERSHIP);

        final OfflinePlayer oldOwner;
        final UUID oldOwnerId;

        synchronized (land) {
            // Another player bought the land meanwhile, or it is being deleted.
            if (findLandOfSign(sign) != land || land.isBankClosed()) {
                Messages.send(player, "signs.12");
                return;
            }

            if (!PlayerBank.withdraw(player, price)) {
                Messages.send(player, "signs.6");
                return;
            }

            oldOwner = land.getOwner();

            oldOwnerId = land.getOwnerId();

            land.setOwner(player);
        }

        OwedMoney.pay(oldOwnerId, price);

        sign.getBlock().breakNaturally();

        MemberManager.removeMemberFromLand(land.getOwner(), land);
        InviteManager.deleteInvitesOfPlayer(land, player);

        Messages.send(player, "signs.10");

        Homestead.callEvent(new LandOwnerUpdateEvent(land, oldOwner, player));
    }

    /* Validates the owner land. */
    private Land validateOwnerLand(Player player, Chunk chunk) {
        final Land land = ChunkManager.getLandOwnsTheChunk(chunk);
        if (land == null || !land.isOwner(player)) {
            Messages.send(player, "signs.11");
            return null;
        }
        return land;
    }

    /* Checks whether the player can rent the land. */
    private boolean canRent(Player player, Land land) {
        if (land == null) {
            Messages.send(player, "signs.12");
            return false;
        }
        if (WarManager.isLandInWar(land.getUniqueId())) {
            Messages.send(player, "signs.13");
            return false;
        }
        if (land.isOwner(player) || MemberManager.isMemberOfLand(land, player) || BanManager.isBanned(land, player)) {
            Messages.send(player, "signs.14");
            return false;
        }
        return true;
    }

    /* Checks whether the player can buy the land. */
    private boolean canPurchase(Player player, Land land) {
        if (land == null) {
            Messages.send(player, "signs.12");
            return false;
        }
        if (WarManager.isLandInWar(land.getUniqueId())) {
            Messages.send(player, "signs.13");
            return false;
        }
        if (land.isOwner(player) || MemberManager.isMemberOfLand(land, player) || BanManager.isBanned(land, player)) {
            Messages.send(player, "signs.14");
            return false;
        }
        final SeRent rent = land.getRent();
        if (rent != null && rent.isRenterer(player)) {
            Messages.send(player, "signs.15");
            return false;
        }
        return true;
    }

    /* Validates the sell price. */
    private PriceValidation validatePriceSell(SignChangeEvent event, Player player) {
        final double price = parseSellPrice(getEventLine(event, 2).trim());

        if (Double.isNaN(price)) {
            Messages.send(player, "signs.18");
            return null;
        }

        final double min = getLandsConfig().getDouble("selling.min-sell");
        final double max = getLandsConfig().getDouble("selling.max-sell");

        if (price < min || price > max) {
            Messages.send(player, "signs.19", Formatter.getBalance(min), Formatter.getBalance(max));
            return null;
        }
        return new PriceValidation(price);
    }

    /* Parses the sell price. */
    private double parseSellPrice(String priceStr) {
        if (priceStr.isEmpty() || priceStr.contains("-")) return Double.NaN;

        try {
            final double price = parseFormattedPrice(priceStr);
            return Double.isFinite(price) ? price : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /* Parses the duration. */
    private long parseDuration(String duration) {
        if (duration == null || duration.isEmpty()) return 0;
        try {
            final String numStr = duration.replaceAll("[^0-9]", "");
            if (numStr.isEmpty()) return 0;

            final long num = Long.parseLong(numStr);
            final String units = duration.replaceAll("[0-9]", "").toLowerCase();
            if (units.isEmpty()) return 0;

            return switch (units.charAt(0)) {
                case 's' -> num * 1000;
                case 'm' -> num * 60 * 1000;
                case 'h' -> num * 60 * 60 * 1000;
                case 'd' -> num * 24 * 60 * 60 * 1000;
                case 'w' -> num * MS_PER_WEEK;
                default -> 0;
            };
        } catch (Exception e) {
            return 0;
        }
    }

    /* Formats the millis to readable. */
    private String formatMillisToReadable(long millis) {
        if (millis < 1000) return millis + "ms";

        final long seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60;
        final long minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60;
        final long hours = TimeUnit.MILLISECONDS.toHours(millis) % 24;
        final long days = TimeUnit.MILLISECONDS.toDays(millis) % 7;
        final long weeks = TimeUnit.MILLISECONDS.toDays(millis) / 7;

        final StringBuilder sb = new StringBuilder();
        appendTimeUnit(sb, weeks, "Week");
        appendTimeUnit(sb, days, "Day");
        appendTimeUnit(sb, hours, "Hour");
        appendTimeUnit(sb, minutes, "Minute");
        appendTimeUnit(sb, seconds, "Second");
        return sb.toString().trim();
    }

    /* Appends the time unit. */
    private void appendTimeUnit(StringBuilder sb, long value, String unit) {
        if (value > 0) {
            sb.append(value).append(' ').append(unit);
            if (value != 1) sb.append('s');
            sb.append(' ');
        }
    }

    /* Parses the formatted price. */
    private double parseFormattedPrice(String input) throws NumberFormatException {
        String cleanInput = input.replaceAll("[^0-9.,]", "").trim();

        if (cleanInput.matches(".*,\\d{2}$")) {
            cleanInput = cleanInput.replace(".", "").replace(",", ".");
        } else if (cleanInput.matches(".*\\.\\d{2}$")) {
            cleanInput = cleanInput.replace(",", "");
        } else if (cleanInput.chars().filter(c -> c == ',' || c == '.').count() == 1) {
            cleanInput = cleanInput.replace(",", "").replace(".", "");
        }

        final double multiplier = switch (lastCharLower(input)) {
            case 'k' -> 1_000;
            case 'm' -> 1_000_000;
            case 'b' -> 1_000_000_000;
            default -> 1;
        };

        return Double.parseDouble(cleanInput) * multiplier;
    }

    /* Parses the formatted duration. */
    private long parseFormattedDuration(String input) throws NumberFormatException {
        input = input.toLowerCase();
        final double num = Double.parseDouble(input.replaceAll("[^0-9.]", ""));

        if (input.contains("second")) return (long) (num * 1000);
        if (input.contains("minute")) return (long) (num * 60 * 1000);
        if (input.contains("hour")) return (long) (num * 60 * 60 * 1000);
        if (input.contains("day")) return (long) (num * 24 * 60 * 60 * 1000);
        if (input.contains("week")) return (long) (num * MS_PER_WEEK);

        return parseDuration(input);
    }

    /* Returns the last character in lower case. */
    private char lastCharLower(String input) {
        if (input == null || input.isEmpty()) return 0;
        return Character.toLowerCase(input.charAt(input.length() - 1));
    }

    /* Kinds of Homestead signs. */
    private enum SignType {
        WELCOME("[welcome]"),
        RENT("[rent]"),
        SELL("[hsell]");

        private final String identifier;

        /* Creates a new SignType instance. */
        SignType(String identifier) {
            this.identifier = identifier;
        }

        /* Parses a sign type from its text. */
        @Nullable
        static SignType fromString(String input) {
            final String normalized = input.trim().toLowerCase();
            for (SignType type : values()) {
                if (type.identifier.equals(normalized)) return type;
            }
            return null;
        }
    }

    /* Validates and formats a sign. */
    private interface SignFormatter {
        /* Validates and formats the sign. */
        boolean validateAndFormat(SignChangeEvent event, Player player, Land land);
    }

    /* Result of a sign price check. */
    private record PriceValidation(double value) {
    }
}