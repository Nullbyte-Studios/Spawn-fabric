# Changelog

## 2.4.4-fabric.1

Initial Fabric port of Spawn 2.4.4 for Minecraft `1.21.1`, `1.21.11`, and `26.3` (Stonecutter).

### Added

- `/spawn`, `/spawn <player>`, `/spawn set`, and `/spawn reload` Brigadier commands with tab-completion and `fabric-permissions-api` integration preserving all upstream `spawn.*` permission nodes.
- Gson configuration files in `config/spawn/` (`config.json`, `messages.json`, `location.json`) preserving all upstream keys and defaults.
- MiniMessage and legacy `&` color/formatting support via bundled `adventure-platform-fabric`, including empty-string message suppression.
- Configurable command cooldowns, per-player 20-tick teleport delays with movement cancellation (`cancel-on-move`) and optional `blindness` effect.
- Automatic teleports on join (`only-first-join`), world/dimension change (`check-on-join`), falling into the void (`check-height`), and death respawn (with `ignore-bed-spawn` and `ignore-anchor-spawn` preserving respawn anchor charges when ignored).
- World whitelist/blacklist filtering, gamemode restrictions, fall-damage reset, head-rotation preservation, and configurable particle/sound effects supporting both Bukkit enum names and Minecraft resource IDs.
- Modrinth Fabric update checker (`plugin.update-checks`).
- JUnit 5 unit test suite (`1.21.1`, `1.21.11`, `26.3`) and Fabric GameTest integration suite (`1.21.11`, `26.3`).
