package autosaveworld.features.luckperms;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import autosaveworld.core.GlobalConstants;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.utils.FileUtils;
import autosaveworld.utils.SchedulerUtils;

public class LuckPermsRestore {

	private static final String RESTORE_FILE = "asw-restore.json.gz";
	private static final long SAFETY_TIMEOUT = 60 * 1000L;
	private static final String[] DATABASE_FILES = {"luckperms-h2-v2.mv.db", "luckperms-h2.mv.db", "luckperms-sqlite.db"};

	private static File getPendingFile() {
		return new File(GlobalConstants.getAutoSaveWorldFolder(), "luckperms-restore.pending");
	}

	public static void restore(final CommandSender sender, final String name, final boolean withConfig, final boolean force) {
		new Thread("AutoSaveWorld LuckPermsRestore") {
			@Override
			public void run() {
				try {
					doRestore(sender, name, withConfig, force);
				} catch (Throwable t) {
					MessageLogger.exception("LuckPerms restore failed", t);
					reply(sender, "&4LuckPerms restore failed: " + t.getMessage());
				}
			}
		}.start();
	}

	private static synchronized void doRestore(CommandSender sender, String name, boolean withConfig, boolean force) throws IOException {
		List<String> backups = LuckPermsBackup.getBackups();
		if (name.equalsIgnoreCase("latest") && !backups.isEmpty()) {
			name = backups.get(backups.size() - 1);
		} else if (!backups.contains(name)) {
			name = name + ".zip";
		}
		if (!backups.contains(name)) {
			reply(sender, "&4LuckPerms backup not found");
			return;
		}

		File folder = LuckPermsBackup.getLuckPermsFolder();
		File config = new File(folder, LuckPermsBackup.CONFIG_ENTRY);
		folder.mkdirs();
		String timestamp = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss").format(System.currentTimeMillis());

		File restoreconfig = new File(folder, "asw-restore-config.yml");
		unpack(new File(LuckPermsBackup.getBackupsFolder(), name), new File(folder, RESTORE_FILE), restoreconfig);

		try {
			if (LuckPermsBackup.isEnabled()) {
				try {
					LuckPermsBackup.create(SAFETY_TIMEOUT);
				} catch (IOException e) {
					if (!force) {
						reply(sender, "&4Current LuckPerms data could not be saved, nothing was changed. Add force to restore anyway");
						return;
					}
				}
				restoreConfig(sender, config, restoreconfig, withConfig, timestamp);
				runImport();
				reply(sender, "&9Restoring LuckPerms backup " + name);
			} else {
				for (String database : DATABASE_FILES) {
					File file = new File(folder, database);
					if (file.exists()) {
						Files.move(file.toPath(), new File(folder, database + ".broken-" + timestamp).toPath());
					}
				}
				restoreConfig(sender, config, restoreconfig, withConfig, timestamp);
				Files.write(getPendingFile().toPath(), name.getBytes("UTF-8"));
				reply(sender, "&9LuckPerms is not running. Backup " + name + " will be restored after the next server restart");
			}
		} finally {
			restoreconfig.delete();
		}
	}

	private static void restoreConfig(CommandSender sender, File config, File restoreconfig, boolean withConfig, String timestamp) throws IOException {
		if (!restoreconfig.exists() || (config.exists() && !withConfig)) {
			return;
		}
		if (config.exists()) {
			Files.move(config.toPath(), new File(config.getParentFile(), "config.yml.old-" + timestamp).toPath());
		}
		Files.copy(restoreconfig.toPath(), config.toPath());
		reply(sender, "&9LuckPerms config restored, restart the server to apply it");
	}

	static void unpack(File backup, File data, File config) throws IOException {
		try (ZipFile zip = new ZipFile(backup)) {
			ZipEntry entry = zip.getEntry(LuckPermsBackup.DATA_ENTRY);
			if (entry == null) {
				throw new IOException("Backup contains no LuckPerms data");
			}
			try (InputStream in = zip.getInputStream(entry)) {
				if (!LuckPermsBackup.isComplete(in)) {
					throw new IOException("Backup is damaged");
				}
			}
			try (InputStream in = zip.getInputStream(entry)) {
				Files.copy(in, data.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
			ZipEntry configentry = zip.getEntry(LuckPermsBackup.CONFIG_ENTRY);
			if (configentry != null) {
				try (InputStream in = zip.getInputStream(configentry)) {
					Files.copy(in, config.toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	private static void runImport() {
		SchedulerUtils.callSyncTaskAndWait(new Runnable() {
			@Override
			public void run() {
				Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "luckperms import " + RESTORE_FILE + " --replace");
			}
		});
	}

	public static void runPending() {
		if (!getPendingFile().exists()) {
			for (File file : FileUtils.safeListFiles(LuckPermsBackup.getLuckPermsFolder())) {
				if (file.getName().equals(RESTORE_FILE) || file.getName().startsWith(LuckPermsBackup.EXPORT_PREFIX)) {
					file.delete();
				}
			}
		}
		SchedulerUtils.scheduleSyncTask(new Runnable() {
			@Override
			public void run() {
				File pending = getPendingFile();
				if (pending.exists()) {
					if (!LuckPermsBackup.isEnabled()) {
						MessageLogger.warn("LuckPerms restore is pending, but LuckPerms is not running");
						return;
					}
					pending.delete();
					MessageLogger.warn("Restoring LuckPerms backup");
					runImport();
					return;
				}
				if (LuckPermsBackup.isInstalled() && !LuckPermsBackup.isEnabled() && !LuckPermsBackup.getBackups().isEmpty()) {
					MessageLogger.warn("LuckPerms failed to start. Use /asw luckperms restore latest to restore the last backup");
				}
			}
		}, 100);
	}

	private static void reply(final CommandSender sender, final String message) {
		SchedulerUtils.scheduleSyncTask(new Runnable() {
			@Override
			public void run() {
				MessageLogger.sendMessage(sender, message);
			}
		});
	}

}
