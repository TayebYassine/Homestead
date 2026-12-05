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
- Language files: `commands.rent.16`, `commands.storage.3`, `commands.mergeaccept.5`, `commands.withdraw.9`, `commands.delete.4` and, in Spanish and Hungarian, `op_reload`, `op_updates` and `op_protectionmode` are new. They are added to existing files at the start.
- Addons: `PlayerBank.deposit`, `SeRent.clearRenter` and `RegionManager.payBankToOwner` have new signatures, `Region.getLocation` and `getWelcomeSign` are `null` while the world is not loaded.
- Known limit: a war that was running when the server stopped has no time-out after the start.

## Recent Releases

- [5.2.2.2 (latest)](https://www.spigotmc.org/resources/homestead-%E2%80%94-advanced-land-claiming-plugin.121873/update?update=649023)
- [5.2.2.1](https://www.spigotmc.org/resources/homestead-%E2%80%94-advanced-land-claiming-plugin.121873/update?update=644785)
- [5.2.2.0](https://www.spigotmc.org/resources/homestead-%E2%80%94-advanced-land-claiming-plugin.121873/update?update=644672)
- [5.2.1.0](https://www.spigotmc.org/resources/homestead-%E2%80%94-advanced-land-claiming-plugin.121873/update?update=642947)

## Version History

| Release | Series | API |    Supported?    |
|:-------:|:------:|:---:|:----------------:|
| 5.2.2.x | 5.x | 1.21.10 | :material-check: |
| 5.2.1.0 | 5.x | 1.21.10 | :material-close: |
| 5.2.0.0 | 5.x | 1.21.10 | :material-close: |
| 5.1.0.1 | 5.x | 1.21.9 | :material-close: |
| 5.1.0.0 | 5.x | 1.21.9 | :material-close: |
| 5.0.x | 5.x | 1.21.9 | :material-close: |
| 4.x | 4.x | 1.21.x | :material-close: |

## Checking for Updates

```
/hsadmin updates
```

!!! warning "Keep Updated"

    Regular updates include security patches and bug fixes. Check for updates weekly.
