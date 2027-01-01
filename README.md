# AutoSaveWorld 4.17

Saves, backups, purge, restarts and world regeneration for Spigot and Paper 1.13 - 26.4.1.

Fork of [AutoSaveWorld](https://github.com/Shevchik/AutoSaveWorld) by _Shevchik_, continued by FemBoysAreCut3. Existing `config.yml` and `configmsg.yml` files keep working.

For servers older than 1.13 use the [original version](https://github.com/Shevchik/AutoSaveWorld).

The plugin manager was removed, use [PlugManX](https://modrinth.com/plugin/plugmanx) instead.

## New options

| Option | Default | Meaning |
|---|---|---|
| `save.enabled` | `true` | Turns the save interval off, `/save` still works |
| `backup.luckperms.enabled` | `true` | Adds LuckPerms data and config to every backup |
| `backup.luckperms.MaxNumberOfBackups` | `15` | Number of LuckPerms backups to keep |
| `purge.wg.removeusers` | `true` | Removes inactive players from regions that stay |

## LuckPerms

| Command | Meaning |
|---|---|
| `/asw luckperms backup` | Creates a backup now |
| `/asw luckperms list` | Lists the backups |
| `/asw luckperms restore <backup or latest> [config] [force]` | Replaces all LuckPerms data with the backup |

Backups are stored in `plugins/AutoSaveWorld/luckperms-backups`. They contain the LuckPerms `config.yml` and therefore the database password.

## Cloud backups

- Dropbox: `backup.dropbox.token` accepts an access token or `appkey:appsecret:refreshtoken`.
- Google Drive: `authfilepath` is the path to the JSON key file, `rootfolderid` is the last part of the folder URL.

## Build

`mvn package`

## License

GNU GPLv3, see `LICENSE`.
