# Changelog

First pre-release: **March 27th, 2024**  
First stable release: **January 11th, 2025**

## Unreleased

What an administrator may notice.

**Protection**

- A plant, vine, fire, sculk or other growth does not spread from one land into another, also not the owner's own into a neighbour's.
- A painting or item frame in a claim stays when the block it hangs on, or the block in its place, is changed in other land.
- Pressure plates and tripwires: the player behind an animal, a leash, an arrow or a thrown item needs the flag. Mobs that walk by themselves still press them.
- An ender pearl or chorus fruit that lands in a claim needs `teleport` there, also when it was thrown in the same claim.
- Harmful splash and lingering potions leave out what their thrower may not hurt by hand. Without a player behind them, they need `projectiles` from outside.
- Spawn eggs are judged where the mob appears. Arrows on targets, pots, chorus flowers, dripstone, TNT, campfires and candles need the flag of that block.
- A minecart that may not enter a claim is stopped at the border and no longer removed. A rider with `vehicles` passes.
- A claim flight that ends in the air costs no fall damage once, whichever way it ends.
- Banned players are sent out without loading chunks, also as passengers, and cannot ride into the land.
- TNT is not primed from other land or by players without `ignite`, a trident does not call lightning beside animals its thrower may not hurt, and nobody pushes what he may not hurt.
- Not judged, because the events are too frequent: hoppers that pull across a border, and redstone that crosses one.

**Data**

- A stop that cannot store the data writes `unsaved-<time>.db` into the plugin folder. As long as such a file is there, the next start protects all claims but changes nothing. The console says how to put the data back. `/hsadmin reload` looks again at once.
- A row the database refuses is logged once and tried again with every export, the other rows are stored. `/hsadmin export` says how many were left out.
- A failed export is tried again after 10 and 30 seconds, then at the interval. Until then nothing can be claimed, unclaimed, bought or paid. `/hsadmin protectionmode` says why.
- MySQL, MariaDB and PostgreSQL get a connect timeout of 10 and a socket timeout of 60 seconds, unless the JDBC parameters name them. A stop waits for the database for 20 seconds at most.
- `clean-startup` deletes no region whose owner's name is unknown and nothing of a world that is not loaded. One warning says how many there are.
- A storage that cannot be read is kept under `unreadable` in `storages.yml`, an unreadable file as `storages.yml.unreadable-<time>`. Whoever opens the storage is told.
- A change of `database.provider` by reload deletes nothing in the other database that this server did not read there.

**Money and regions**

- The answer of the economy plugin decides. Money that cannot be paid out (unknown player, refused) is kept in `owed.yml` and paid later.
- An `owed.yml` that cannot be read is kept as `owed.yml.unreadable-<time>`, and one that cannot be moved either is never written over. A payment that cannot be written down in `owed.yml` is not made and is tried again later.
- A region whose bank cannot be paid to its owner is not deleted. The deposits of its renters come back.
- Two players who confirm the same rent: the first one gets it, the other one pays nothing.
- A merge is refused while the storage of the region that would disappear holds items.
- A wager is never more than the bank of the loser holds.
- A region in a war cannot be deleted or merged, from either side, until the war ends. Its messages `commands.delete.5` and `commands.mergeaccept.6` are new. Its upkeep waits until the war ends, so no land is taken while it fights.
- Language files: `commands.rent.16`, `commands.storage.3`, `commands.mergeaccept.5`, `commands.withdraw.9`, `commands.delete.4` and, in Spanish and Hungarian, `op_reload`, `op_updates` and `op_protectionmode` are new. They are added to existing files at the start.
- Addons: `PlayerBank.deposit`, `SeRent.clearRenter` and `RegionManager.payBankToOwner` have new signatures, `Region.getLocation` and `getWelcomeSign` are `null` while the world is not loaded.
- Known limit: a war that was running when the server stopped has no time-out after the start.

## Recent Releases

- [6.0.0.1 (latest)](https://www.spigotmc.org/resources/121873/update?update=657931)
- [6.0.0.0](https://www.spigotmc.org/resources/121873/update?update=657024)

## Version History

| Release | Series |  API   |    Supported?    |
|:-------:|:------:|:------:|:----------------:|
| 6.0.0.1 |  6.x   |  26.1  | :material-check: |
| 6.0.0.0 |  6.x   |  26.1  | :material-check: |
|   5.x   |  5.x   | 1.21.9 | :material-close: |
|   4.x   |  4.x   | 1.21.x | :material-close: |

## Checking for Updates

Run the following command in your server's console:

```
/hsadmin updates
```

!!! warning "Keep Updated"

    Regular updates include security patches and bug fixes. Check for updates weekly.
