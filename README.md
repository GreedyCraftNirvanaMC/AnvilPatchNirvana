# AnvilPatchNirvana

A NeoForge port of [Anvil Patch – Lawful 1.1.1](https://github.com/LumberWizard/Anvil-Patch/tree/5a656f199908c54f35cbfa2b75166578b0e997a4) by Lumber Wizard (Yotam Gur). The mod changes the vanilla anvil in Minecraft 1.21.1. It removes the 40-level limit by default. Survival players must still pay the displayed cost.

## Installation

Use Java 21 and NeoForge 21.1.268 for Minecraft 1.21.1. Place the release JAR in the `mods` folder on the client and server. No other mods are required.

NeoForge reports a loading error if `anvilfix` is present. When `apotheosis` is loaded, the level limit in this mod is disabled. Anvil recipes that other mods have already supplied through `AnvilUpdateEvent` keep their own output and cost.

## Server settings

NeoForge creates `config/anvilpatchnirvana-server.toml` when a world starts. A file of the same name in the world's `serverconfig` directory takes precedence. The server supplies these settings to joining NeoForge clients. The Mods screen offers English and Simplified Chinese labels when editing is available.

| Setting | Default | Effect |
| --- | --- | --- |
| `levelCap` | `-1` | A negative one disables the limit. With a nonnegative limit, repairs and merges must cost strictly less than the configured value. |
| `costIncreaseSetting` | `REMOVE_REPAIR_SCALING` | Controls when prior work affects the price and the result. |
| `breakEnchantLevelCap` | `false` | If enabled, a merge preserves existing above-maximum levels. Two Sharpness V books still give V, and two Sharpness VIII books give VIII. |
| `breakChance` | `0.12` | Probability from 0 to 1 of damaging the anvil by one stage on a survival use. |

### Prior work

| Mode | Charge on repair | Increase on repair | Charge on enchantment | Increase on enchantment |
| --- | --- | --- | --- | --- |
| `KEEP` | Yes | Yes | Yes | Yes |
| `REMOVE_REPAIR_SCALING` | Yes | No | Yes | Yes |
| `ENCHANTMENT_ONLY` | No | No | Yes | Yes |
| `REMOVE` | No | No | No | No |

An operation that applies at least one compatible enchantment counts as enchanting, even if it also restores durability. When charged, prior work adds both inputs' `minecraft:repair_cost` values. When increased, the result gets twice the larger value plus one. Otherwise it keeps the left input's value. A rename with an empty right slot uses vanilla rules, including the 39-level maximum.

For example, repairing an iron sword with 80 damage and 63 prior work consumes two iron ingots. The default mode charges 65 levels and keeps the prior work at 63. With `KEEP` the next prior work value is 127.

## Changes from Forge 1.12.2

- The new mod ID is `anvilpatchnirvana`. Copy preferred values from the old Forge configuration manually. The old `.cfg` file is not imported.
- The mod registers no blocks, items or custom world data. It reads Minecraft 1.21.1 item components and leaves world conversion to Minecraft. Back up old worlds before upgrading.
- Enchantment applicability, compatibility and costs use the current item hooks and data-driven enchantments, including creative-mode applicability. The old rarity table and login packet have been replaced by Minecraft enchantment costs and NeoForge server config sync.
- A stack of enchanted books in the right slot supplies one book per merge. Repair materials are consumed only as needed. Valid operations at 40 levels or more display their numeric cost. A shorter label keeps long prices clear of the inventory title.

## Development

Use the included Gradle wrapper and JDK 21. The project pins NeoForge 21.1.268 with Parchment 2024.11.17 and disables automatic JDK downloads.

```powershell
.\gradlew.bat build runGameTestServer
.\gradlew.bat runClient
```

The six GameTests use real anvil menus and cover all penalty modes, experience checks, material consumption, damage chance, enchantment conflicts and level limits, renaming, stackable books and integer saturation. GameTest classes and the empty test structure are excluded from the release JAR in `build/libs`. The optional [MCP Test](https://github.com/GreedyCraftNirvanaMC/mcptest-1.21.1) client bridge belongs only in a local development instance.

## GitHub Actions

[Build](https://github.com/GreedyCraftNirvanaMC/AnvilPatchNirvana/actions/workflows/build.yml) runs the Gradle build and GameTests on branch pushes and pull requests. Each successful run keeps its verified runtime JAR for seven days.

Use **Run workflow** under [CurseForge](https://github.com/GreedyCraftNirvanaMC/AnvilPatchNirvana/actions/workflows/curseforge.yml) to preview a tag such as `beta-1.0.0`. The preview builds and checks `anvilpatchnirvana-1.21.1-1.0.0.jar` without uploading to CurseForge. The version in the JAR follows the tag and keeps the Minecraft version prefix.

To enable publishing, set the Actions variable `CURSEFORGE_PROJECT_ID` to the numeric ID of the AnvilPatchNirvana project and grant this repository access to the `CURSEFORGE_TOKEN` Actions secret. Update [CHANGELOG.md](CHANGELOG.md) before creating a release tag. Pushing a new `alpha-X.Y.Z`, `beta-X.Y.Z` or `release-X.Y.Z` tag publishes the verified JAR with the corresponding release type for NeoForge on both client and server.

## License

The original mod is distributed under the [MIT license](LICENSE.md). The NeoForge MDK retains its [template license](TEMPLATE_LICENSE.txt). Both notices are included in the JAR.
