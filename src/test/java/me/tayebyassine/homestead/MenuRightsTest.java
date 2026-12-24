package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.menus.region.ClaimedChunksMenu;
import me.tayebyassine.homestead.gui.menus.subarea.SubAreaMembers;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/** What a click in two menus needs besides the menu. */
class MenuRightsTest extends LandFixture {

    private MockedStatic<PlayerSound> sounds;
    private MockedStatic<LogManager> logs;
    private SubsetArea area;

    @BeforeEach
    void start() {
        sounds = Mockito.mockStatic(PlayerSound.class);
        logs = Mockito.mockStatic(LogManager.class);
        for (Player player : new Player[]{owner, friend, visitor, stranger, op}) {
            Mockito.when(player.hasPermission(Mockito.anyString())).thenAnswer(call ->
                    !call.getArgument(0).equals("homestead.operator"));
            java.util.UUID id = player.getUniqueId();
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
        }
        area = new SubsetArea(12, 10, "s", WORLD, Mockito.mock(SeBlock.class), Mockito.mock(SeBlock.class), 0, new SeRent(), 1);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
    }

    @AfterEach
    void stop() {
        sounds.close();
        logs.close();
    }

    private static void call(Class<?> menu, String name, Object... arguments) throws Exception {
        for (Method method : menu.getDeclaredMethods()) {
            if (!method.getName().equals(name)) continue;
            method.setAccessible(true);
            method.invoke(Mockito.mock(menu, Mockito.CALLS_REAL_METHODS), arguments);
            return;
        }
        fail(name);
    }

    private boolean teleports(Player player) throws Exception {
        Mockito.clearInvocations(player);
        call(ClaimedChunksMenu.class, "handleTeleport", player, region, ChunkManager.findChunk(WORLD, OWN, 0));
        return Mockito.mockingDetails(player).getInvocations().stream()
                .anyMatch(call -> call.getMethod().getName().equals("closeInventory"));
    }

    @Test
    void teleportToAChunk() throws Exception {
        assertTrue(teleports(owner));
        assertTrue(teleports(op));
        assertTrue(teleports(friend));
        assertFalse(teleports(visitor), "a member without the flag");
        flags(visitor, PlayerFlag.TELEPORT_SPAWN);
        assertTrue(teleports(visitor));
        assertFalse(teleports(stranger));
        region.setPlayerFlags(PlayerFlag.TELEPORT_SPAWN.getBitmask());
        assertFalse(teleports(stranger), "open to visitors, but no member");
        Mockito.when(owner.hasPermission("homestead.actions.regions.teleport")).thenReturn(false);
        assertFalse(teleports(owner), "the permission is still needed");
    }

    private LandMember inArea(Player player) {
        LandMember row = new LandMember(900 + player.getUniqueId().getLeastSignificantBits(), player.getUniqueId(),
                LandMember.LinkageType.SUBSET_AREA, 12, 0, 0, 0, 1);
        Homestead.LAND_MEMBER_CACHE.putOrUpdate(row);
        return row;
    }

    private boolean removes(Player clicker, LandMember row) throws Exception {
        PaginationMenu.ClickContext context = Mockito.mock(PaginationMenu.ClickContext.class);
        Mockito.when(context.instance()).thenReturn(Mockito.mock(PaginationMenu.class));
        call(SubAreaMembers.class, "handleRemoveMember", clicker, region, area, row, context);
        return !MemberManager.isMemberOfSubArea(area, row);
    }

    @Test
    void removeFromASubArea() throws Exception {
        LandMember row = inArea(visitor);
        assertTrue(removes(owner, row), "the owner is no member of the sub-area himself");
        Mockito.clearInvocations(owner);
        logs.clearInvocations();
        removes(owner, row);
        logs.verifyNoInteractions();
        row = inArea(visitor);
        assertFalse(removes(friend, row), "without the control flag");
        MemberManager.getMemberOfRegion(10, friend).setControlFlags(ControlFlag.MANAGE_SUBAREAS.getBitmask());
        assertTrue(removes(friend, row), "with it");
        row = inArea(visitor);
        assertTrue(removes(op, row));
        row = inArea(visitor);
        assertFalse(removes(stranger, row));
        inArea(owner);
        Homestead.LAND_MEMBER_CACHE.remove(row.getUniqueId());
        logs.clearInvocations();
        removes(owner, row);
        logs.verifyNoInteractions();
    }
}
