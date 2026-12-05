# Spawn (Fabric)

Unofficial Fabric port of [Spawn](https://github.com/rockquiet/Spawn) by **rockquiet** ([Modrinth](https://modrinth.com/plugin/spawn)).

Highly configurable server-side spawn mod. Teleport to a custom spawnpoint by command or on join, death, void fall, or dimension change. Vanilla clients can join without installing the mod.

## Supported Versions

- **Minecraft:** `1.21 – 1.21.1`, `1.21.11`, `26.3`
- **Loader:** Fabric (`>=0.20`)
- **Environment:** Server-side (`*` — works on dedicated servers and integrated singleplayer/LAN; not required on clients)

## Requirements

- [Fabric API](https://modrinth.com/mod/fabric-api) *(Required)*
- Bundled inside the mod jar: `fabric-permissions-api` and `adventure-platform-fabric` (MiniMessage + legacy `&` color/formatting support)

## Differences from the plugin

- `world-list` and the saved spawn use dimension IDs (`minecraft:overworld`, `minecraft:the_nether`) instead of Bukkit world names.
- "First join" means the player has never left the server before (`minecraft:leave_game` statistic), so players who joined before the mod was installed count as returning.
- A broken JSON file on `/spawn reload` is reported and the previous settings stay active.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/spawn` | `spawn.use` (everyone) | Teleport to spawn (subject to cooldown, delay, world list, and gamemode rules) |
| `/spawn <player>` | `spawn.others` (op) | Teleport another online player to spawn |
| `/spawn set` | `spawn.set` (op) | Set spawn at your current dimension, coordinates, and rotation |
| `/spawn reload` | `spawn.reload` (op) | Reload `config.json`, `messages.json`, and `location.json` |

## Permissions

| Permission | Default | Description |
|---|---|---|
| `spawn.use` | true | Use `/spawn` |
| `spawn.others` | op | Teleport other players to spawn |
| `spawn.set` | op | Set spawn at current position |
| `spawn.reload` | op | Reload all configuration files |
| `spawn.bypass.cooldown` | op | Bypass `/spawn` cooldown |
| `spawn.bypass.delay` | op | Bypass `/spawn` teleport delay |
| `spawn.bypass.cancel-on-move` | op | Bypass movement cancellation during delay |
| `spawn.bypass.void-teleport` | op | Bypass teleport-out-of-void |
| `spawn.bypass.respawn-teleport` | op | Bypass teleport-on-respawn |
| `spawn.bypass.join-teleport` | op | Bypass teleport-on-join |
| `spawn.bypass.world-change` | op | Bypass teleport-on-world-change |
| `spawn.bypass.world-list` | op | Bypass world whitelist/blacklist |
| `spawn.bypass.gamemode-restriction` | op | Bypass gamemode restriction |

## Configuration (`config/spawn/`)

Generated automatically on first startup with all upstream keys preserved in JSON:

- `config/spawn/config.json`:
  - `plugin`: `update-checks`, `list-type` (`disabled` | `blacklist` | `whitelist`), `world-list` (`minecraft:overworld` or `overworld`), `gamemode-restricted`, `gamemode-list`
  - `use-player-head-rotation`: `enabled`
  - `fall-damage`: `enabled`
  - `teleport-on-join`: `enabled`, `only-first-join`
  - `teleport-cooldown`: `enabled`, `seconds`
  - `teleport-delay`: `enabled`, `seconds`, `cancel-on-move`, `blindness`
  - `teleport-out-of-void`: `enabled`, `check-height`
  - `teleport-on-respawn`: `enabled`, `ignore-bed-spawn`, `ignore-anchor-spawn`
  - `teleport-on-world-change`: `enabled`, `check-on-join`
  - `particles`: `enabled`, `particle` (supports both Bukkit names like `PORTAL` and Minecraft IDs like `minecraft:portal`), `amount`
  - `sounds`: `enabled`, `sound` (supports both Bukkit names like `ENTITY_ENDERMAN_TELEPORT` and Minecraft IDs like `minecraft:entity.enderman.teleport`), `volume`, `pitch`
- `config/spawn/messages.json`: all upstream message keys with `%prefix%`, `%player%`, `%cooldown%`, `%delay%`, `%gamemode%`, MiniMessage tags, and `&` formatting codes (`""` disables a message)
- `config/spawn/location.json`: persisted spawn dimension, coordinates, yaw, and pitch

## Building & Testing

Requires Java 25:

```bash
./gradlew build
./gradlew :1.21.11:runGameTest :26.3:runGameTest
```

Outputs are written to `versions/<mc>/build/libs/`.

## License

Released under the [MIT License](LICENSE). Please report Fabric-port issues to this repository rather than the upstream plugin author.
