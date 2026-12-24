package me.tayebyassine.homestead.listeners.signs;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.region.RegionOwnerUpdateEvent;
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
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.platform.PlatformBridge;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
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

    private final SignFormatter welcomeFormatter = (event, player, region) -> {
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
                colored(region.getName(), ChatColor.DARK_GREEN, "<dark_green>"),
                "", ""
        );
        region.setWelcomeSign(new SeLocation(event.getBlock().getLocation()));
        return false;
    };
    private final SignFormatter rentFormatter = (event, player, region) -> {
        if (!isFeatureEnabled("renting.enabled")) {
            Messages.send(player, "signs.0");
            return true;
        }

        formatSignLines(event,
                colored("[Rent]", ChatColor.GREEN, "<green>"),
                colored(region.getName(), ChatColor.DARK_GREEN, "<dark_green>")
        );
        return false;
    };
    private final SignFormatter sellFormatter = (event, player, region) -> {
        if (!isFeatureEnabled("selling.enabled")) {
            Messages.send(player, "signs.0");
            return true;
        }

        PriceValidation price = validatePriceSell(event, player);
        if (price == null) return true;

        if (hasContentInLines(event, 3)) {
            Messages.send(player, "signs.1");
            return true;
        }

        formatSignLines(event,
                colored("[HSell]", ChatColor.GREEN, "<green>"),
                colored(region.getName(), ChatColor.DARK_GREEN, "<dark_green>"),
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
        String line = sign.getLine(index);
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
     * Returns the region a rent or sell sign speaks for: the one it stands in, if the sign names it and
     * was written for its owner.
     *
     * @param sign the sign
     * @return the result
     */
    private static Land findRegionOfSign(Sign sign) {
        Land region = ChunkManager.getRegionOwnsTheChunk(sign.getBlock().getChunk());
        String writtenFor = sign.getPersistentDataContainer().get(WRITTEN_FOR, PersistentDataType.STRING);

        if (region == null || RegionManager.findRegion(getSignLine(sign, 1)) != region
                || !region.getOwnerId().toString().equals(writtenFor)) {
            return null;
        }

        return region;
    }

    /* Returns the regions config. */
    private static RegionsFile getRegionsConfig() {
        return Resources.get(ResourceType.Regions);
    }

    /* Checks whether welcome signs are enabled. */
    private static boolean isWelcomeSignsEnabled() {
        return getRegionsConfig().isWelcomeSignEnabled();
    }

    /* Checks whether the feature is enabled. */
    private static boolean isFeatureEnabled(String path) {
        return getRegionsConfig().getBoolean(path);
    }

    /* Finds the region of the welcome sign. */
    private static Land findRegionOfWelcomeSign(Block block) {
        if (!block.getType().name().toLowerCase().contains("sign")) return null;

        Land region = ChunkManager.getRegionOwnsTheChunk(block.getChunk());
        if (region == null) return null;

        return block.getState() instanceof Sign sign
                && getSignLine(sign, 0).equalsIgnoreCase("[Welcome]") ? region : null;
    }

    /* Handles the sign change event. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        SignType type = SignType.fromString(plain(getEventLine(event, 0)));
        if (type == null) return;

        Player player = event.getPlayer();
        if (Database.refusesChanges(player)) {
            event.setCancelled(true);
            return;
        }

        Land region = validateOwnerRegion(player, event.getBlock().getChunk());
        if (region == null) {
            event.getBlock().breakNaturally();
            return;
        }

        boolean shouldBreak = switch (type) {
            case WELCOME -> welcomeFormatter.validateAndFormat(event, player, region);
            case RENT -> rentFormatter.validateAndFormat(event, player, region);
            case SELL -> sellFormatter.validateAndFormat(event, player, region);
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
        Land region = ChunkManager.getRegionOwnsTheChunk(event.getBlock().getChunk());

        if (SignType.fromString(plain(getEventLine(event, 0))) == null
                || region == null || !region.isOwner(event.getPlayer())) {
            mark(event, null);
        }
    }

    /* Handles the player right click sign event. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerRightClickSign(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block clickedBlock = event.getClickedBlock();
        if (!(clickedBlock.getState() instanceof Sign sign)) return;

        SignType type = SignType.fromString(getSignLine(sign, 0));
        if (type == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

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
        if (findRegionOfWelcomeSign(event.getBlock()) != null && Database.refusesChanges(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /* Handles the sign break event. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSignBreak(BlockBreakEvent event) {
        Land region = findRegionOfWelcomeSign(event.getBlock());
        if (region != null) region.setWelcomeSign(null);
    }

    /* Handles the rent interaction action. */
    private void handleRentInteraction(Player player, Sign sign, Block signBlock) {
        try {
            Land region = findRegionOfSign(sign);
            if (!canRent(player, region)) return;

            SeRent existingRent = region.getRent();
            SubsetArea subArea = SubAreaManager.findSubAreaHasLocationInside(signBlock.getLocation());
            if (subArea != null) {
                existingRent = subArea.getRent();
            }

            if (existingRent.hasRenter()) {
                Messages.send(player, "signs.17");
                return;
            }

            new RentConfirmationMenu(player, region, subArea, existingRent);
        } catch (NumberFormatException e) {
            Messages.send(player, "signs.5");
        }
    }

    /* Handles the sell interaction action. */
    private void handleSellInteraction(Player player, Sign sign, Block signBlock) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.REGION_TRANSFER_OWNERSHIP)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        try {
            double price = parseFormattedPrice(getSignLine(sign, 2));

            Land region = findRegionOfSign(sign);
            if (!canPurchase(player, region)) return;

            if (price > PlayerBank.get(player)) {
                Messages.send(player, "signs.6");
                return;
            }

            executePurchase(player, region, price, sign);

        } catch (NumberFormatException e) {
            Messages.send(player, "signs.5");
        }
    }

    /* Runs the purchase command. */
    private void executePurchase(Player player, Land region, double price, Sign sign) {
        Cooldown.startCooldown(player, Cooldown.Type.REGION_TRANSFER_OWNERSHIP);

        final OfflinePlayer oldOwner;
        final UUID oldOwnerId;

        synchronized (region) {
            // Another player bought the region meanwhile, or it is being deleted.
            if (findRegionOfSign(sign) != region || region.isBankClosed()) {
                Messages.send(player, "signs.12");
                return;
            }

            if (!PlayerBank.withdraw(player, price)) {
                Messages.send(player, "signs.6");
                return;
            }

            oldOwner = region.getOwner();

            oldOwnerId = region.getOwnerId();

            region.setOwner(player);
        }

        OwedMoney.pay(oldOwnerId, price);

        sign.getBlock().breakNaturally();

        MemberManager.removeMemberFromRegion(region.getOwner(), region);
        InviteManager.deleteInvitesOfPlayer(region, player);

        Messages.send(player, "signs.10");

        Homestead.callEvent(new RegionOwnerUpdateEvent(region, oldOwner, player));
    }

    /* Validates the owner region. */
    private Land validateOwnerRegion(Player player, Chunk chunk) {
        Land region = ChunkManager.getRegionOwnsTheChunk(chunk);
        if (region == null || !region.isOwner(player)) {
            Messages.send(player, "signs.11");
            return null;
        }
        return region;
    }

    /* Checks whether the player can rent the region. */
    private boolean canRent(Player player, Land region) {
        if (region == null) {
            Messages.send(player, "signs.12");
            return false;
        }
        if (WarManager.isRegionInWar(region.getUniqueId())) {
            Messages.send(player, "signs.13");
            return false;
        }
        if (region.isOwner(player) || MemberManager.isMemberOfRegion(region, player) || BanManager.isBanned(region, player)) {
            Messages.send(player, "signs.14");
            return false;
        }
        return true;
    }

    /* Checks whether the player can buy the region. */
    private boolean canPurchase(Player player, Land region) {
        if (region == null) {
            Messages.send(player, "signs.12");
            return false;
        }
        if (WarManager.isRegionInWar(region.getUniqueId())) {
            Messages.send(player, "signs.13");
            return false;
        }
        if (region.isOwner(player) || MemberManager.isMemberOfRegion(region, player) || BanManager.isBanned(region, player)) {
            Messages.send(player, "signs.14");
            return false;
        }
        SeRent rent = region.getRent();
        if (rent != null && rent.isRenterer(player)) {
            Messages.send(player, "signs.15");
            return false;
        }
        return true;
    }

    /* Validates the sell price. */
    private PriceValidation validatePriceSell(SignChangeEvent event, Player player) {
        double price = parseSellPrice(getEventLine(event, 2).trim());

        if (Double.isNaN(price)) {
            Messages.send(player, "signs.18");
            return null;
        }

        double min = getRegionsConfig().getDouble("selling.min-sell");
        double max = getRegionsConfig().getDouble("selling.max-sell");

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
            double price = parseFormattedPrice(priceStr);
            return Double.isFinite(price) ? price : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /* Parses the duration. */
    private long parseDuration(String duration) {
        if (duration == null || duration.isEmpty()) return 0;
        try {
            String numStr = duration.replaceAll("[^0-9]", "");
            if (numStr.isEmpty()) return 0;

            long num = Long.parseLong(numStr);
            String units = duration.replaceAll("[0-9]", "").toLowerCase();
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

        long seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60;
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60;
        long hours = TimeUnit.MILLISECONDS.toHours(millis) % 24;
        long days = TimeUnit.MILLISECONDS.toDays(millis) % 7;
        long weeks = TimeUnit.MILLISECONDS.toDays(millis) / 7;

        StringBuilder sb = new StringBuilder();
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

        double multiplier = switch (lastCharLower(input)) {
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
        double num = Double.parseDouble(input.replaceAll("[^0-9.]", ""));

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
        static SignType fromString(String input) {
            String normalized = input.trim().toLowerCase();
            for (SignType type : values()) {
                if (type.identifier.equals(normalized)) return type;
            }
            return null;
        }
    }

    /* Validates and formats a sign. */
    private interface SignFormatter {
        /* Validates and formats the sign. */
        boolean validateAndFormat(SignChangeEvent event, Player player, Land region);
    }

    /* Result of a sign price check. */
    private record PriceValidation(double value) {
    }
}