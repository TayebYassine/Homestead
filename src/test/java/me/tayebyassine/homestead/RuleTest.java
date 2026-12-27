package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.ProtectionHandler;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The rule every handler of the land protection asks. */
class RuleTest extends LandFixture {

    /** Opens the protected rule to the test. */
    private static final class Rule extends ProtectionHandler {
        static boolean same(LandFixture f, int a, int b) {
            return sameLand(land(f.block(a)), land(f.at(b)));
        }

        static boolean reach(LandFixture f, int a, int b) {
            return mayReach(land(f.block(a)), land(f.block(b)), WorldFlag.WILDERNESS_PISTONS);
        }

        static boolean explode(LandFixture f, int a, int b) {
            final List<Block> blocks = new ArrayList<>(List.of(f.block(b)));
            keepClaimedBlocks(blocks, land(f.block(a)), WorldFlag.EXPLOSION_DAMAGE);
            return !blocks.isEmpty();
        }

        boolean player(LandFixture f, Player player, int chunk) {
            final boolean[] allowed = {true};
            checkClaimedPlayerFlag(player, f.at(chunk), PlayerFlag.PLACE_BLOCKS, () -> allowed[0] = false);
            return allowed[0];
        }

        boolean world(LandFixture f, int chunk) {
            final boolean[] allowed = {true};
            checkClaimedWorldFlag(f.at(chunk), WorldFlag.ENTITY_GRIEFING, () -> allowed[0] = false);
            return allowed[0];
        }
    }

    @Test
    void sameLand() {
        assertTrue(Rule.same(this, OWN, OWN));
        assertTrue(Rule.same(this, OWN, SECOND), "same owner");
        assertTrue(Rule.same(this, SECOND, OWN), "same owner");
        assertTrue(Rule.same(this, FREE, FREE2), "unclaimed");
        assertFalse(Rule.same(this, OWN, NEIGHBOUR));
        assertFalse(Rule.same(this, NEIGHBOUR, OWN));
        assertFalse(Rule.same(this, FREE, OWN));
        assertFalse(Rule.same(this, OWN, FREE));
        assertFalse(Rule.same(this, LOST, LOST), "a claim without a land is nobody's");
        assertFalse(Rule.same(this, LOST, OWN));
        assertFalse(Rule.same(this, OWN, LOST));
        assertFalse(Rule.same(this, LOST, FREE));
        assertFalse(Rule.same(this, FREE, LOST));
    }

    @Test
    void mayReach() {
        assertTrue(Rule.reach(this, OWN, OWN));
        assertTrue(Rule.reach(this, OWN, SECOND), "same owner");
        for (int from : new int[]{OWN, NEIGHBOUR, LOST, FREE}) assertTrue(Rule.reach(this, from, FREE2), "to unclaimed");
        for (int from : new int[]{OWN, NEIGHBOUR, LOST, FREE}) assertFalse(Rule.reach(this, from, LOST), "to a claim without a land");
        for (int from : new int[]{NEIGHBOUR, LOST, FREE}) {
            assertFalse(Rule.reach(this, from, OWN), "flag off");
            allow(land, WorldFlag.WILDERNESS_PISTONS);
            assertTrue(Rule.reach(this, from, OWN), "flag on");
            allow(land);
        }
    }

    @Test
    void explosions() {
        assertFalse(Rule.explode(this, OWN, OWN), "flag off");
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        allow(second, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(Rule.explode(this, OWN, OWN));
        assertTrue(Rule.explode(this, SECOND, OWN), "same owner");
        for (int from : new int[]{NEIGHBOUR, LOST, FREE}) assertFalse(Rule.explode(this, from, OWN));
        for (int from : new int[]{OWN, LOST, FREE}) assertFalse(Rule.explode(this, from, LOST));
        for (int from : new int[]{OWN, LOST, FREE}) assertTrue(Rule.explode(this, from, FREE2), "unclaimed");
    }

    @Test
    void claimsOnly() {
        final Rule rule = new Rule();
        Mockito.when(stranger.getLocation()).thenAnswer(call -> at(FREE));
        for (int chunk : new int[]{FREE, FREE2}) {
            assertTrue(rule.player(this, stranger, chunk));
            assertTrue(rule.world(this, chunk));
        }
        assertTrue(rule.player(this, owner, OWN));
        assertTrue(rule.player(this, friend, OWN));
        assertTrue(rule.player(this, op, LOST));
        assertFalse(rule.player(this, visitor, OWN));
        assertFalse(rule.player(this, stranger, OWN));
        assertFalse(rule.player(this, stranger, LOST));
        assertFalse(rule.world(this, OWN));
        assertFalse(rule.world(this, LOST));
        allow(land, WorldFlag.ENTITY_GRIEFING);
        assertTrue(rule.world(this, OWN));
    }
}
