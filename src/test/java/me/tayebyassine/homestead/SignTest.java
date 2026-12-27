package me.tayebyassine.homestead;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.menus.rent.RentConfirmationMenu;
import me.tayebyassine.homestead.listeners.signs.CustomSignsListener;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.platform.IPlatformBridge;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.*;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Rent, sell and welcome signs: who writes them, and which of them work. */
class SignTest extends LandFixture {

    private final CustomSignsListener listener = new CustomSignsListener();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<String> said = new ArrayList<>();
    private MockedConstruction<RentConfirmationMenu> rents;
    private String[] text;
    private String data;
    private boolean broken;
    private LandsFile config;

    @BeforeEach
    void start() {
        config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isWelcomeSignEnabled()).thenReturn(true);
        Mockito.when(config.getBoolean("renting.enabled")).thenReturn(true);
        Mockito.when(config.getBoolean("selling.enabled")).thenReturn(true);
        Mockito.when(config.getDouble("selling.max-sell")).thenReturn(1000.0);
        fake(Cooldown.class);
        final MockedStatic<PlayerBank> bank = fake(PlayerBank.class);
        bank.when(() -> PlayerBank.get(Mockito.any())).thenReturn(1000.0);
        bank.when(() -> PlayerBank.withdraw(Mockito.any(), Mockito.anyDouble())).thenReturn(true);
        final MockedStatic<Formatter> formatter = fake(Formatter.class);
        formatter.when(() -> Formatter.getBalance(Mockito.anyDouble())).thenAnswer(call -> "$" + call.getArgument(0, Double.class).intValue());
        final IPlatformBridge bridge = Mockito.mock(IPlatformBridge.class);
        Mockito.doAnswer(call -> {
            call.getArgument(0, SignChangeEvent.class).setLine(call.getArgument(1),
                    call.getArgument(2, String.class).replaceAll("<[^>]*>", "§a"));
            return null;
        }).when(bridge).setSignLine(Mockito.any(), Mockito.anyInt(), Mockito.any());
        final MockedStatic<PlatformBridge> platform = fake(PlatformBridge.class);
        platform.when(PlatformBridge::get).thenReturn(bridge);
        rents = Mockito.mockConstruction(RentConfirmationMenu.class);
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString())).thenAnswer(call ->
                said.add(call.getArgument(1)));
        for (Player player : List.of(owner, friend, stranger)) {
            final UUID id = player.getUniqueId();
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
        }
        for (var each : List.of(land, second, neighbour)) each.setRent(new SeRent());
        clean();
    }

    private <T> MockedStatic<T> fake(Class<T> type) {
        final MockedStatic<T> mock = Mockito.mockStatic(type);
        statics.add(mock);
        return mock;
    }

    @AfterEach
    void stop() {
        statics.forEach(MockedStatic::close);
        rents.close();
    }

    private void clean() {
        text = new String[]{"", "", "", ""};
        data = null;
    }

    /** The sign in a land, with the text and the data that are kept here. */
    private Block sign(int land) {
        final Block block = block(land);
        final Sign sign = Mockito.mock(Sign.class);
        final PersistentDataContainer container = Mockito.mock(PersistentDataContainer.class);
        final String[] pending = {data};
        Mockito.when(sign.getBlock()).thenReturn(block);
        Mockito.when(sign.getLocation()).thenAnswer(call -> at(land));
        Mockito.when(sign.getLine(Mockito.anyInt())).thenAnswer(call -> text[call.getArgument(0, Integer.class)]);
        Mockito.when(sign.getPersistentDataContainer()).thenReturn(container);
        Mockito.when(container.get(Mockito.any(), Mockito.any())).thenAnswer(call -> pending[0]);
        Mockito.when(container.has(Mockito.any(), Mockito.any())).thenAnswer(call -> pending[0] != null);
        Mockito.doAnswer(call -> pending[0] = call.getArgument(2)).when(container).set(Mockito.any(), Mockito.any(), Mockito.any());
        Mockito.doAnswer(call -> pending[0] = null).when(container).remove(Mockito.any());
        Mockito.when(sign.update()).thenAnswer(call -> {
            data = pending[0];
            return true;
        });
        Mockito.when(block.getType()).thenReturn(org.bukkit.Material.OAK_SIGN);
        Mockito.when(block.getState()).thenReturn(sign);
        Mockito.when(block.breakNaturally()).thenAnswer(call -> broken = true);
        return block;
    }

    /** Writes on a sign; false when it breaks. */
    private boolean write(Player player, int land, Side side, String... lines) {
        final Block block = sign(land);
        broken = false;
        final String[] now = {"", "", "", ""};
        System.arraycopy(lines, 0, now, 0, lines.length);
        final SignChangeEvent event = event(SignChangeEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(block);
        Mockito.when(event.getSide()).thenReturn(side);
        Mockito.when(event.getLine(Mockito.anyInt())).thenAnswer(call -> now[call.getArgument(0, Integer.class)]);
        Mockito.doAnswer(call -> now[call.getArgument(0, Integer.class)] = call.getArgument(1))
                .when(event).setLine(Mockito.anyInt(), Mockito.any());
        listener.onSignChange(event);
        listener.onOtherSignChange(event);
        if (side == Side.FRONT && !broken) text = now;
        if (broken) clean();
        return !broken;
    }

    private void click(Player player, int land) {
        said.clear();
        final PlayerInteractEvent event = event(PlayerInteractEvent.class);
        final Block block = sign(land);
        Mockito.when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getClickedBlock()).thenReturn(block);
        listener.onPlayerRightClickSign(event);
    }

    private boolean buys(Player player, int landId) {
        click(player, landId);
        final boolean bought = this.land.isOwner(player) || second.isOwner(player);
        this.land.setOwner(owner);
        second.setOwner(owner);
        return bought;
    }

    private boolean rents(Player player, int land) {
        final int before = rents.constructed().size();
        click(player, land);
        return rents.constructed().size() > before;
    }

    @Test
    void theOwnersSignsWork() {
        assertTrue(write(owner, OWN, Side.FRONT, "[HSell]", "", "50"));
        assertTrue(buys(stranger, OWN));
        assertTrue(write(owner, OWN, Side.FRONT, "[Rent]"));
        assertTrue(rents(stranger, OWN));
        assertFalse(rents(friend, OWN), "members, as before");
        assertTrue(write(owner, OWN, Side.FRONT, "[Welcome]"));
        assertNotNull(land.getWelcomeSign());
        click(stranger, OWN);
        assertEquals(List.of("signs.3"), said);
        assertTrue(write(owner, SECOND, Side.FRONT, "[HSell]", "", "50"));
        assertTrue(buys(stranger, SECOND));
    }

    @Test
    void othersWriteNoSuchSigns() {
        for (String line : List.of("[HSell]", "&a[HSell]", "§a[HSell]", "&l&a[hsell]", "[Rent]", "&a[Rent]", "&a[Welcome]")) {
            for (Player player : List.of(friend, visitor, stranger, op)) {
                assertFalse(write(player, OWN, Side.FRONT, line, "land10", "1"), line);
            }
            assertFalse(write(owner, NEIGHBOUR, Side.FRONT, line, "land12", "1"), line);
            assertFalse(write(owner, LOST, Side.FRONT, line, "land10", "1"), line);
            assertFalse(write(owner, FREE, Side.FRONT, line, "land10", "1"), line);
        }
        assertTrue(write(friend, OWN, Side.FRONT, "hello"), "any other text");
        assertTrue(write(owner, OWN, Side.FRONT, "&a[HSell]", "", "50"), "the owner");
        assertTrue(buys(stranger, OWN));
    }

    private void forged(String type, Player forPlayer) {
        text = new String[]{type, "land10", "$1", ""};
        data = forPlayer == null ? null : forPlayer.getUniqueId().toString();
    }

    @Test
    void textAloneIsNoSign() {
        for (Player writer : new Player[]{null, stranger, friend}) {
            for (int land : new int[]{OWN, SECOND, NEIGHBOUR, LOST, FREE}) {
                forged("[HSell]", writer);
                assertFalse(buys(friend, land));
                assertFalse(buys(stranger, land));
                assertEquals(List.of("signs.12"), said);
                forged("[Rent]", writer);
                assertFalse(rents(stranger, land));
            }
        }
    }

    @Test
    void signsSpeakForTheLandTheyStandIn() {
        for (int land : new int[]{SECOND, NEIGHBOUR, LOST, FREE}) {
            forged("[HSell]", owner);
            assertFalse(buys(stranger, land), "it names another land");
            forged("[Rent]", owner);
            assertFalse(rents(stranger, land), "it names another land");
        }
        forged("[HSell]", owner);
        assertTrue(buys(stranger, OWN));
    }

    @Test
    void theNextOwnerSellsWithHisOwnSign() {
        assertTrue(write(owner, OWN, Side.FRONT, "[HSell]", "", "50"));
        land.setOwner(stranger);
        click(friend, OWN);
        assertTrue(land.isOwner(stranger));
    }

    @Test
    void otherTextEndsTheSign() {
        assertTrue(write(owner, OWN, Side.FRONT, "[HSell]", "", "50"));
        assertTrue(write(friend, OWN, Side.BACK, "hello"));
        assertTrue(buys(stranger, OWN), "the back says nothing");
        assertTrue(write(friend, OWN, Side.FRONT, "hello"));
        text = new String[]{"[HSell]", "land10", "$1", ""};
        assertFalse(buys(stranger, OWN), "written by something else afterwards");
        assertTrue(write(owner, OWN, Side.FRONT, "[HSell]", "", "50"));
        assertTrue(write(owner, OWN, Side.FRONT, "[Welcome]"));
        forgedText();
        assertFalse(buys(stranger, OWN));
        assertTrue(write(owner, OWN, Side.BACK, "[HSell]", "", "50"));
        forgedText();
        assertFalse(buys(stranger, OWN), "the back marks nothing");
    }

    private void forgedText() {
        text = new String[]{"[HSell]", "land10", "$1", ""};
    }

    @Test
    void whatIsOffDoesNothing() {
        Mockito.when(config.isWelcomeSignEnabled()).thenReturn(false);
        Mockito.when(config.getBoolean(Mockito.anyString())).thenReturn(false);
        forged("[HSell]", owner);
        assertFalse(buys(stranger, OWN));
        assertEquals(List.of(), said);
        forged("[Rent]", owner);
        assertFalse(rents(stranger, OWN));
        assertEquals(List.of(), said);
        forged("[Welcome]", owner);
        click(stranger, OWN);
        assertEquals(List.of(), said);
        assertFalse(write(owner, OWN, Side.FRONT, "[HSell]", "", "50"));
    }

    @Test
    void aRefusedBreakKeepsTheWelcomeSign() throws Exception {
        assertEquals(org.bukkit.event.EventPriority.MONITOR, CustomSignsListener.class
                .getMethod("onSignBreak", BlockBreakEvent.class).getAnnotation(org.bukkit.event.EventHandler.class).priority());
        assertTrue(write(owner, OWN, Side.FRONT, "[Welcome]"));
        final BlockBreakEvent event = event(BlockBreakEvent.class);
        final Block block = sign(OWN);
        Mockito.when(event.getBlock()).thenReturn(block);
        listener.onSignBreak(event);
        assertNull(land.getWelcomeSign());
    }

    @Test
    void whatCannotBeStoredIsRefused() throws Exception {
        final String refusal;
        me.tayebyassine.homestead.database.Database.setExportFailing(true);
        try {
            refusal = me.tayebyassine.homestead.database.Database.getRefusalMessage();
            for (String type : List.of("[Welcome]", "[Rent]", "[HSell]")) {
                Mockito.clearInvocations(owner);
                final SignChangeEvent event = event(SignChangeEvent.class);
                final Block block = sign(OWN);
                Mockito.when(event.getPlayer()).thenReturn(owner);
                Mockito.when(event.getBlock()).thenReturn(block);
                Mockito.when(event.getSide()).thenReturn(Side.FRONT);
                Mockito.when(event.getLine(Mockito.anyInt())).thenAnswer(call -> call.getArgument(0, Integer.class) == 0 ? type
                        : call.getArgument(0, Integer.class) == 2 && type.equals("[HSell]") ? "5" : "");
                listener.onSignChange(event);
                assertTrue(event.isCancelled(), type);
                assertNull(data, type);
                assertNull(land.getWelcomeSign(), type);
                Mockito.verify(owner).sendMessage(refusal);
            }
        } finally {
            me.tayebyassine.homestead.database.Database.setExportFailing(false);
        }

        // Other signs are nobody's business.
        final SignChangeEvent other = event(SignChangeEvent.class);
        Mockito.when(other.getLine(Mockito.anyInt())).thenReturn("text");
        me.tayebyassine.homestead.database.Database.setExportFailing(true);
        listener.onSignChange(other);
        assertFalse(other.isCancelled());
        me.tayebyassine.homestead.database.Database.setExportFailing(false);

        assertTrue(write(owner, OWN, Side.FRONT, "[HSell]", "", "5"));
        me.tayebyassine.homestead.database.Database.setExportFailing(true);
        assertFalse(buys(stranger, OWN));
        Mockito.verify(stranger).sendMessage(refusal);
        me.tayebyassine.homestead.database.Database.setExportFailing(false);
        assertTrue(buys(stranger, OWN));
        clean();
        assertTrue(write(owner, OWN, Side.FRONT, "[Rent]"));
        me.tayebyassine.homestead.database.Database.setExportFailing(true);
        assertFalse(rents(friend, NEIGHBOUR));
        Mockito.clearInvocations(stranger);
        assertFalse(rents(stranger, OWN));
        Mockito.verify(stranger).sendMessage(refusal);
        me.tayebyassine.homestead.database.Database.setExportFailing(false);
        assertTrue(rents(stranger, OWN));

        // A welcome sign says the same as before, and cannot be broken.
        clean();
        assertTrue(write(owner, OWN, Side.FRONT, "[Welcome]"));
        assertNotNull(land.getWelcomeSign());
        final org.bukkit.event.EventHandler heard = CustomSignsListener.class.getMethod("beforeSignBreak", BlockBreakEvent.class)
                .getAnnotation(org.bukkit.event.EventHandler.class);
        assertTrue(heard.ignoreCancelled() && heard.priority().getSlot() < org.bukkit.event.EventPriority.MONITOR.getSlot());
        for (boolean failing : new boolean[]{true, false}) {
            me.tayebyassine.homestead.database.Database.setExportFailing(failing);
            Mockito.clearInvocations(stranger);
            click(stranger, OWN);
            assertEquals(List.of("signs.3"), said);
            Mockito.verify(stranger, Mockito.never()).sendMessage(Mockito.anyString());
            final BlockBreakEvent event = event(BlockBreakEvent.class);
            final Block block = sign(OWN);
            Mockito.when(event.getBlock()).thenReturn(block);
            Mockito.when(event.getPlayer()).thenReturn(stranger);
            listener.beforeSignBreak(event);
            assertEquals(failing, event.isCancelled());
            Mockito.verify(stranger, Mockito.times(failing ? 1 : 0)).sendMessage(refusal);
        }
        me.tayebyassine.homestead.database.Database.setExportFailing(true);
        clean();
        final BlockBreakEvent event = event(BlockBreakEvent.class);
        final Block block = sign(OWN);
        Mockito.when(event.getBlock()).thenReturn(block);
        listener.beforeSignBreak(event);
        assertFalse(event.isCancelled(), "a sign without meaning");

        // Only signs in a land are looked at.
        text = new String[]{"[Welcome]", "", "", ""};
        final Block stone = sign(OWN), lost = sign(LOST);
        Mockito.when(stone.getType()).thenReturn(org.bukkit.Material.STONE);
        for (Block each : List.of(stone, lost)) {
            Mockito.clearInvocations(each);
            Mockito.when(event.getBlock()).thenReturn(each);
            listener.beforeSignBreak(event);
            assertFalse(event.isCancelled());
            Mockito.verify(each, Mockito.never()).getState();
        }
        me.tayebyassine.homestead.database.Database.setExportFailing(false);
    }
}
