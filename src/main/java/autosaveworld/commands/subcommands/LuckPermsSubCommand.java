package autosaveworld.commands.subcommands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.bukkit.command.CommandSender;

import autosaveworld.commands.ISubCommand;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.luckperms.LuckPermsBackup;
import autosaveworld.features.luckperms.LuckPermsRestore;

public class LuckPermsSubCommand implements ISubCommand {

	private final List<String> cmds = Arrays.asList("backup", "list", "restore");

	@Override
	public void handle(final CommandSender sender, String[] args) {
		switch (args[0].toLowerCase()) {
			case "backup": {
				backup(sender);
				break;
			}
			case "list": {
				MessageLogger.sendMessage(sender, "LuckPerms backups: " + LuckPermsBackup.getBackups());
				break;
			}
			case "restore": {
				if (args.length < 2) {
					MessageLogger.sendMessage(sender, "&4Not enough args");
					break;
				}
				List<String> flags = Arrays.asList(args).subList(2, args.length);
				LuckPermsRestore.restore(sender, args[1], flags.contains("config"), flags.contains("force"));
				break;
			}
			default: {
				MessageLogger.sendMessage(sender, "Invalid LuckPerms command");
				break;
			}
		}
	}

	private void backup(final CommandSender sender) {
		new Thread("AutoSaveWorld LuckPermsBackup") {
			@Override
			public void run() {
				try {
					MessageLogger.sendMessage(sender, "&9LuckPerms backup created: " + LuckPermsBackup.create().getName());
				} catch (Throwable t) {
					MessageLogger.exception("Failed LuckPerms backup", t);
					MessageLogger.sendMessage(sender, "&4LuckPerms backup failed: " + t.getMessage());
				}
			}
		}.start();
	}

	@Override
	public List<String> tabComplete(CommandSender sender, String[] args) {
		if (args.length == 1) {
			return filter(cmds, args[0]);
		}
		if (args[0].equalsIgnoreCase("restore")) {
			if (args.length == 2) {
				List<String> names = new ArrayList<String>(LuckPermsBackup.getBackups());
				names.add("latest");
				return filter(names, args[1]);
			}
			return filter(Arrays.asList("config", "force"), args[args.length - 1]);
		}
		return Collections.emptyList();
	}

	private static List<String> filter(List<String> values, String prefix) {
		List<String> result = new ArrayList<String>();
		for (String value : values) {
			if (value.startsWith(prefix.toLowerCase())) {
				result.add(value);
			}
		}
		return result;
	}

	@Override
	public int getMinArguments() {
		return 1;
	}

}
