package autosaveworld.features.luckperms;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.GlobalConstants;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.BackupUtils;
import autosaveworld.features.backup.utils.ZipUtils;
import autosaveworld.utils.FileUtils;
import autosaveworld.utils.SchedulerUtils;

public class LuckPermsBackup {

	static final String PLUGIN = "LuckPerms";
	static final String CONFIG_ENTRY = "config.yml";
	static final String DATA_ENTRY = "luckperms.json.gz";
	static final String EXPORT_PREFIX = "asw-export-";

	private static final long EXPORT_TIMEOUT = 10 * 60 * 1000L;
	private static final long MIN_COMPARE_SIZE = 2048;

	public static boolean isInstalled() {
		return Bukkit.getPluginManager().getPlugin(PLUGIN) != null;
	}

	public static boolean isEnabled() {
		return Bukkit.getPluginManager().isPluginEnabled(PLUGIN);
	}

	public static File getBackupsFolder() {
		return new File(GlobalConstants.getAutoSaveWorldFolder(), "luckperms-backups");
	}

	static File getLuckPermsFolder() {
		Plugin plugin = Bukkit.getPluginManager().getPlugin(PLUGIN);
		return plugin != null ? plugin.getDataFolder() : new File(GlobalConstants.getPluginsFolder(), PLUGIN);
	}

	public static List<String> getBackups() {
		return BackupUtils.findBackups(Arrays.asList(FileUtils.safeList(getBackupsFolder())));
	}

	public static synchronized File create() throws IOException {
		return create(EXPORT_TIMEOUT);
	}

	static synchronized File create(long timeout) throws IOException {
		if (!isEnabled()) {
			throw new IOException("LuckPerms is not enabled");
		}
		String timestamp = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss").format(System.currentTimeMillis());
		final String exportname = EXPORT_PREFIX + timestamp;
		File export = new File(getLuckPermsFolder(), exportname + ".json.gz");
		File backup = new File(getBackupsFolder(), timestamp + ".zip");
		try {
			SchedulerUtils.callSyncTaskAndWait(new Runnable() {
				@Override
				public void run() {
					Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "luckperms export " + exportname);
				}
			});
			waitForExport(export, timeout);
			return pack(export, new File(getLuckPermsFolder(), CONFIG_ENTRY), backup);
		} finally {
			export.delete();
		}
	}

	private static void waitForExport(File export, long timeout) throws IOException {
		long end = System.currentTimeMillis() + timeout;
		long lastsize = -1;
		while (System.currentTimeMillis() < end) {
			long size = export.length();
			if ((size > 0) && (size == lastsize) && isComplete(export)) {
				return;
			}
			lastsize = size;
			try {
				Thread.sleep(500);
			} catch (InterruptedException e) {
			}
			if (!AutoSaveWorld.getInstance().isEnabled()) {
				throw new IOException("Plugin was disabled while waiting for the LuckPerms export");
			}
		}
		throw new IOException("LuckPerms export did not finish in time");
	}

	static boolean isComplete(File file) {
		try (InputStream in = new FileInputStream(file)) {
			return isComplete(in);
		} catch (IOException e) {
			return false;
		}
	}

	static boolean isComplete(InputStream stream) throws IOException {
		InputStream in = new GZIPInputStream(stream, 65536);
		byte[] buffer = new byte[65536];
		int last = -1;
		int read;
		while ((read = in.read(buffer)) != -1) {
			for (int i = read - 1; i >= 0; i--) {
				if (!Character.isWhitespace(buffer[i])) {
					last = buffer[i];
					break;
				}
			}
		}
		return last == '}';
	}

	static File pack(File export, File config, File backup) throws IOException {
		File folder = backup.getParentFile();
		folder.mkdirs();
		File incomplete = new File(folder, "incomplete.zip");
		try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(incomplete))) {
			restrictAccess(incomplete);
			if (config.isFile() && !ZipUtils.zipFile(zip, config, CONFIG_ENTRY)) {
				throw new IOException("Unable to read LuckPerms config");
			}
			if (!ZipUtils.zipFile(zip, export, DATA_ENTRY)) {
				throw new IOException("Unable to read LuckPerms export");
			}
		}
		List<String> existing = BackupUtils.findBackups(Arrays.asList(FileUtils.safeList(folder)));
		long previous = existing.isEmpty() ? 0 : getDataSize(new File(folder, existing.get(existing.size() - 1)));
		Files.move(incomplete.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
		if ((previous > MIN_COMPARE_SIZE) && (export.length() < previous / 5)) {
			MessageLogger.warn("LuckPerms backup is much smaller than the previous one, old backups are kept");
			return backup;
		}
		int max = AutoSaveWorld.getInstance().getMainConfig().backupLuckPermsMaxNumberOfBackups;
		for (String old : BackupUtils.findBackupsToDelete(Arrays.asList(FileUtils.safeList(folder)), max)) {
			new File(folder, old).delete();
		}
		return backup;
	}

	private static void restrictAccess(File file) {
		file.setReadable(false, false);
		file.setReadable(true, true);
	}

	private static long getDataSize(File backup) {
		try (ZipFile zip = new ZipFile(backup)) {
			ZipEntry entry = zip.getEntry(DATA_ENTRY);
			return entry != null ? entry.getSize() : 0;
		} catch (IOException e) {
			return 0;
		}
	}

}
