package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** An explosion breaks a claimed block only from the same land and only when its land allows it. */
class ExplosionTest extends LandFixture {

    private static final int[] LANDS = {OWN, SECOND, NEIGHBOUR, LOST, FREE};
    private static final List<Class<? extends Entity>> EXPLOSIVES = List.of(TNTPrimed.class, Creeper.class,
            ExplosiveMinecart.class, EnderCrystal.class, LargeFireball.class, EnderDragon.class, Pig.class);

    private final EntityProtectionHandler entities = new EntityProtectionHandler();
    private final BlockProtectionHandler blocks = new BlockProtectionHandler();

    private static WorldFlag flag(Class<? extends Entity> type) {
        if (AbstractWindCharge.class.isAssignableFrom(type)) return WorldFlag.WINDCHARGE_BURST;
        return type == Wither.class || type == WitherSkull.class ? WorldFlag.WITHER_DAMAGE : WorldFlag.EXPLOSION_DAMAGE;
    }

    /** The lands that lose a block when the entity explodes in one of them; null when the event was cancelled. */
    private List<Integer> explode(Entity entity, int from) {
        final EntityExplodeEvent event = event(EntityExplodeEvent.class);
        final List<Block> list = list();
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getLocation()).thenReturn(at(from));
        Mockito.when(event.blockList()).thenReturn(list);
        entities.onEntityExplode(event);
        return event.isCancelled() ? null : chunks(list);
    }

    private List<Integer> explode(int from) {
        final Block centre = block(from);
        final BlockExplodeEvent event = event(BlockExplodeEvent.class);
        final List<Block> list = list();
        Mockito.when(event.getBlock()).thenReturn(centre);
        Mockito.when(event.blockList()).thenReturn(list);
        blocks.onBlockExplode(event);
        return event.isCancelled() ? null : chunks(list);
    }

    private List<Block> list() {
        final List<Block> list = new ArrayList<>();
        for (int land : LANDS) list.add(block(land));
        return list;
    }

    private static List<Integer> chunks(List<Block> list) {
        return list.stream().map(block -> block.getX() >> 4).toList();
    }

    @TestFactory
    List<DynamicTest> entityExplodes() {
        final List<DynamicTest> tests = new ArrayList<>();
        final List<Class<? extends Entity>> types = new ArrayList<>(EXPLOSIVES);
        types.addAll(List.of(WindCharge.class, BreezeWindCharge.class, Wither.class, WitherSkull.class));
        for (Class<? extends Entity> type : types) tests.add(DynamicTest.dynamicTest(type.getSimpleName(), () -> {
            final WorldFlag flag = flag(type);
            final boolean wither = flag == WorldFlag.WITHER_DAMAGE;
            for (Land land : List.of(land, second, neighbour)) allow(land);
            assertEquals(List.of(FREE), explode(entity(type, FREE), FREE), "flags off, from unclaimed land");
            for (int from : new int[]{OWN, NEIGHBOUR, LOST}) {
                assertEquals(wither ? List.of(FREE) : null, explode(entity(type, from), from), "flags off, from " + from);
            }
            allow(land, flag);
            allow(neighbour, flag);
            assertEquals(List.of(OWN, FREE), explode(entity(type, OWN), OWN), "own land, flag on");
            assertEquals(List.of(FREE), explode(entity(type, FREE), FREE), "unclaimed land, flag on");
            assertEquals(List.of(NEIGHBOUR, FREE), explode(entity(type, NEIGHBOUR), NEIGHBOUR), "neighbour, flag on");
            assertEquals(wither ? List.of(FREE) : null, explode(entity(type, LOST), LOST), "no land");
            allow(second, flag);
            assertEquals(List.of(OWN, SECOND, FREE), explode(entity(type, SECOND), SECOND), "the owner's second land");
        }));
        return tests;
    }

    @Test
    void blockExplodes() {
        assertEquals(List.of(FREE), explode(FREE));
        for (int from : new int[]{OWN, NEIGHBOUR, LOST}) assertNull(explode(from));
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        allow(neighbour, WorldFlag.EXPLOSION_DAMAGE);
        assertEquals(List.of(OWN, FREE), explode(OWN), "own land");
        assertEquals(List.of(NEIGHBOUR, FREE), explode(NEIGHBOUR));
        assertEquals(List.of(FREE), explode(FREE));
        allow(second, WorldFlag.EXPLOSION_DAMAGE);
        assertEquals(List.of(OWN, SECOND, FREE), explode(OWN));
    }

    @Test
    void explosionOfAPlayer() {
        assertEquals(List.of(OWN, SECOND, FREE), explode(owner, FREE));
        assertEquals(List.of(OWN, FREE), explode(friend, FREE));
        assertEquals(List.of(FREE), explode(visitor, OWN), "never cancelled");
        assertEquals(List.of(NEIGHBOUR, FREE), explode(stranger, FREE));
        assertEquals(List.of(OWN, SECOND, NEIGHBOUR, LOST, FREE), explode(op, FREE));
        flags(visitor, PlayerFlag.BREAK_BLOCKS);
        assertEquals(List.of(OWN, FREE), explode(visitor, OWN));
    }

    @Test
    void tntOnUnclaimedBlocksStaysBelowSeaLevel() {
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).isTntRestrictedToBelowSeaLevel()).thenReturn(true);
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        assertEquals(List.of(OWN), explode(entity(TNTPrimed.class, OWN), OWN), "from a claim");
        assertEquals(List.of(), explode(entity(TNTPrimed.class, FREE), FREE), "from unclaimed land");
        assertEquals(List.of(FREE), explode(entity(Creeper.class, FREE), FREE), "only tnt");
        Mockito.when(world.getSeaLevel()).thenReturn(Y);
        assertEquals(List.of(FREE), explode(entity(TNTPrimed.class, FREE), FREE), "below");
    }

    @Test
    void worldRulesOfUnclaimedLandStay() {
        final FlagsFile flags = Resources.get(ResourceType.Flags);
        Mockito.when(flags.isWildernessFlagsEnabled()).thenReturn(true);
        Mockito.when(flags.getWorldWorldFlags("world")).thenReturn(0L);
        assertNull(explode(FREE), "block");
        assertEquals(List.of(), explode(entity(Wither.class, FREE), FREE), "wither");
        assertNull(explode(entity(WindCharge.class, FREE), FREE), "wind charge");
        assertEquals(List.of(FREE), explode(entity(TNTPrimed.class, FREE), FREE), "tnt has no rule there");
    }
}
