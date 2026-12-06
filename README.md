# Fabrically Christmas

A **server-side only** Fabric mod for Minecraft **1.20.1**. Players join with a plain vanilla client: no client install needed.

- **Advent calendar**: `/advent` opens a chest-style calendar with one window per day (Dec 13–24 by default). Click today's window to get that day's gift.
- **Santa NPC**: an admin places Santa with `/santa place`. Players right-click him for a random gift from a weighted list, with a cooldown.
- **Present hunt**: admins hide presents around the world. Players right-click each one to claim a gift, with a bonus for finding them all and a `/presents top` leaderboard. Unfound presents sparkle when you get close.
- **Wrapped presents**: `/wrap <player> [message]` gift-wraps the item in your hand. Only that player can open it, and presents wrapped in December stay shut until Christmas Day.

## Install
1. `./gradlew build`, then copy `build/libs/fabricallychristmas-1.0.0.jar` into the server's `mods/` folder.
2. The server also needs [Fabric API](https://modrinth.com/mod/fabric-api) for 1.20.1.
3. Start the server once to create `config/fabricallychristmas.json`, edit it, then run `/christmas reload`.

## Commands
| Command | Who | What |
|---|---|---|
| `/advent` | everyone | Open the advent calendar |
| `/advent reset <player> [day]` | op | Let a player open a window (or all windows) again |
| `/santa place` | op | Put Santa where you stand, facing you |
| `/santa remove [radius]` | op | Remove the nearest Santa (default 5 blocks) |
| `/santa reset <player>` | op | Clear a player's Santa cooldown |
| `/christmas reload` | op | Reload the config |
| `/presents` | everyone | Your present hunt progress |
| `/presents top` | everyone | Present hunt leaderboard |
| `/presents place` | op | Hide a new present on the block you're looking at |
| `/presents add` / `remove` | op | Turn the block you're looking at into a present, or back into a normal block |
| `/presents list` | op | Every hidden present and its location |
| `/presents reset <player>` | op | Clear a player's hunt progress |
| `/wrap <player> [message]` | everyone | Gift-wrap the item in your hand |

Ops in creative mode can also just break a hidden present to remove it. Everyone else can't break them.

## Config highlights (`config/fabricallychristmas.json`)
- `timezone`: what "today" means, e.g. `"Europe/London"`. Empty = server time zone.
- `debugDateOverride`: set to e.g. `"2026-12-15"` to test without waiting. **Clear it before going live.**
- `advent.firstDay` / `advent.lastDay` / `advent.month`: which days get windows.
- `advent.allowLateOpening`: if `true`, missed windows can still be opened later in the month.
- `advent.gifts`: map of day → list of gifts. Every gift in the list is given.
- `santa.cooldownMode`: `DAILY`, `ONCE_PER_YEAR`, or `INTERVAL` (uses `cooldownMinutes`).
- `santa.gifts`: weighted list; one entry is picked at random.
- `santa.entityType` / `santa.entityNbt`: what Santa is made of (/summon-style SNBT). The default is a red-dressed armour stand.
  To give him a proper face, swap the `player_head` `SkullOwner` for a texture-based Santa head from a head database site.

- `presentHeadTexture`: what presents look like. Paste the base64 **Value** of a gift-box head from a head database site (e.g. minecraft-heads.com) and both hunt presents and wrapped presents become that head. Left empty, they're red shulker boxes (`presentFallbackItem`).
- `hunt.gifts` / `hunt.completionGifts`: a random gift per present found, plus a bonus for finding them all.
- `wrap.openMonth` / `wrap.openDay`: presents wrapped in that month before that day wait until it (default: 25 December). Presents wrapped at any other time open straight away. `wrap.recipientOnly` stops other players opening them.

A gift entry looks like:
```json
{ "item": "minecraft:diamond", "count": 3, "name": "&bShiny!", "nbt": "", "commands": ["xp add %player% 5 levels"], "weight": 1 }
```
`name` supports `&` colour codes. `nbt` is the same SNBT you'd use in `/give`. `commands` run as the server, and `%player%` becomes the player's name.

Progress is stored per world in `world/data/fabricallychristmas.dat` and keyed by year, so the calendar resets every Christmas.

## Tests
```
./gradlew test          # unit tests: date rules, cooldowns, layout, gifts, config (seconds, no game needed)
./gradlew runGametest   # game tests: boots a headless 1.20.1 server and exercises the calendar screen and Santa
```
- Unit tests live in `src/test`. They use `fabric-loader-junit`, so Minecraft classes like `ItemStack` work.
- Game tests live in `src/gametest`, a separate source set that is **not** included in the release jar. They use fake players, so no client is needed. A JUnit-style report is written to `build/gametest/junit.xml`, which is handy for CI.

### Coverage
JaCoCo measures which lines the tests run:
```
./gradlew test                          # unit test coverage: build/reports/jacoco/test/html/index.html
./gradlew test runGametest jacocoFullReport   # unit + game tests: build/reports/jacoco/full/html/index.html
```
CI shows the combined coverage on each run's summary page and uploads the HTML report.

## Static analysis
[Error Prone](https://errorprone.info) runs on every compile and catches common bugs (wrong `equals`, missing `switch` cases and so on).
Error Prone findings and ordinary compiler warnings both **fail the build** (`-Werror`), so fix them rather than ignoring them.
If a check is genuinely wrong for this code, turn it off in `build.gradle` with `options.errorprone.disable("CheckName")`.

## Dependency lockfiles
Every dependency version is pinned in `gradle.lockfile`, and every Gradle plugin version in `buildscript-gradle.lockfile`.
Commit both. A build fails if it would resolve a different version than the lockfile says, so upgrades are always deliberate.
After changing any version (in `gradle.properties` or `build.gradle`), refresh the locks:
```
./gradlew dependencies buildEnvironment --write-locks
```
Loom's locally generated Minecraft jar isn't locked. Its version comes from `minecraft_version` and `yarn_mappings`.

## Code style
Java code is formatted with [google-java-format](https://github.com/google/google-java-format) through the Spotless Gradle plugin:
```
./gradlew spotlessApply   # reformat everything
./gradlew spotlessCheck   # check only (also runs as part of ./gradlew build)
```
Because `build` runs the check, CI fails if code isn't formatted. Run `spotlessApply` before committing.

GitHub Actions runs both test suites on every push and pull request (`.github/workflows/test.yml`). Test reports and the built jar are uploaded as artifacts on each run.

## Releasing
Releases are built by GitHub Actions (`.github/workflows/release.yml`). Do either of these:
- **From GitHub:** Releases → *Draft a new release* → create a tag like `v1.1.0` → *Publish release*.
- **From the command line:** `git tag v1.1.0` then `git push origin v1.1.0`. The release is created for you, with notes generated from recent commits.

The workflow builds from the tag, runs all the tests, and attaches `fabricallychristmas-1.1.0.jar` to the release.
The **tag sets the version** (overriding `mod_version` in `gradle.properties`), and a tag with a suffix like `v1.1.0-beta.1` is marked as a pre-release.
If any test fails, nothing is attached.
