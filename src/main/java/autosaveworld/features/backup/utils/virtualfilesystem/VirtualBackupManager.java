/**
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 */

package autosaveworld.features.backup.utils.virtualfilesystem;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.GlobalConstants;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.BackupSource;
import autosaveworld.features.backup.BackupUtils;
import autosaveworld.features.backup.InputStreamFactory;
import autosaveworld.features.backup.utils.PipedZip;
import autosaveworld.utils.FileUtils;

public class VirtualBackupManager {

	public static Builder builder() {
		return new Builder();
	}

	private String backuppath;
	private List<String> worlds;
	private boolean backupplugins;
	private List<String> otherfolders;
	private List<String> excludefolders;
	private int maxbackups;
	private boolean zip;
	private VirtualFileSystem vfs;

	private VirtualBackupManager(String backuppath, List<String> worlds, boolean backupplugins, List<String> otherfolders, List<String> excludefolders, int maxbackups, boolean zip, VirtualFileSystem vfs) {
		this.backuppath = backuppath;
		this.worlds = worlds;
		this.backupplugins = backupplugins;
		this.otherfolders = otherfolders;
		this.excludefolders = excludefolders;
		this.maxbackups = maxbackups;
		this.zip = zip;
		this.vfs = vfs;
	}

	private static final int MAX_FAILED_IN_ROW = 5;

	private int uploaded;
	private int failed;
	private int failedInRow;

	public void backup() throws IOException {
		vfs.createAndEnterDirectory(backuppath);
		vfs.createAndEnterDirectory("backups");

		vfs.createAndEnterDirectory(new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss").format(System.currentTimeMillis()));

		for (String folder : AutoSaveWorld.getInstance().getMainConfig().backupLFSExtFolders) {
			excludefolders.add(new File(folder, "backups").getAbsolutePath());
		}

		List<BackupSource> sources = BackupSource.fromWorlds(worlds, excludefolders);
		if (backupplugins) {
			sources.add(new BackupSource(GlobalConstants.getPluginsFolder(), "plugins", excludefolders));
		}
		for (String otherfolder : otherfolders) {
			sources.add(BackupSource.fromFolder(otherfolder, excludefolders));
		}

		for (BackupSource source : sources) {
			MessageLogger.debug("Backuping folder " + source.getFolder());
			if (zip) {
				zipAndUploadDirectory(source);
			} else {
				uploadDirectory(source, source.getFolder(), source.getName());
			}
			MessageLogger.debug("Backuped folder " + source.getFolder());
		}

		File luckperms = AutoSaveWorld.getInstance().getBackupThread().getLuckPermsBackup();
		if (luckperms != null) {
			uploadFile(luckperms, "luckperms.zip");
		}

		vfs.leaveDirectory();

		if ((failed > 0) || (uploaded == 0)) {
			throw new IOException("Backup is incomplete, " + failed + " files failed to upload, old backups are kept");
		}

		for (String old : BackupUtils.findBackupsToDelete(vfs.getEntries(), maxbackups)) {
			MessageLogger.debug("Deleting oldest backup " + old);
			vfs.deleteDirectoryRecursive(old);
		}
	}

	private void uploadDirectory(BackupSource source, File folder, String name) throws IOException {
		vfs.createAndEnterDirectory(name);
		for (File child : FileUtils.safeListFiles(folder)) {
			if (child.isDirectory()) {
				if (!BackupUtils.isExcluded(source.getExcludes(), source.getFolder(), child)) {
					uploadDirectory(source, child, child.getName());
				}
			} else if (!BackupUtils.isSkipped(child) && !BackupUtils.isExcluded(source.getExcludes(), source.getFolder(), child)) {
				uploadFile(child, child.getName());
			}
		}
		vfs.leaveDirectory();
	}

	private void uploadFile(final File file, String name) throws IOException {
		store(name, new StreamOpener() {
			@Override
			public InputStream open() throws IOException {
				return InputStreamFactory.getFileInputStream(file);
			}
		});
	}

	private void zipAndUploadDirectory(final BackupSource source) throws IOException {
		store(source.getName() + ".zip", new StreamOpener() {
			@Override
			public InputStream open() throws IOException {
				return PipedZip.startZIP(source);
			}
		});
	}

	private static interface StreamOpener {
		public InputStream open() throws IOException;
	}

	private void store(String name, StreamOpener opener) throws IOException {
		IOException error = null;
		for (int attempt = 0; attempt < 2; attempt++) {
			InputStream stream;
			try {
				stream = opener.open();
			} catch (IOException e) {
				MessageLogger.warn("Failed to backup file: " + name + ", reason: " + e.getMessage());
				return;
			}
			try {
				vfs.createFile(name, stream);
				uploaded++;
				failedInRow = 0;
				return;
			} catch (IOException e) {
				error = e;
			} finally {
				try {
					stream.close();
				} catch (IOException e) {
				}
			}
			try {
				vfs.deleteFile(name);
			} catch (IOException e) {
			}
		}
		MessageLogger.exception("Failed to backup file: " + name, error);
		failed++;
		if (++failedInRow >= MAX_FAILED_IN_ROW) {
			throw new IOException("Too many failed uploads in a row, old backups are kept", error);
		}
	}

	public static class Builder {

		private String backuppath;
		private List<String> worlds;
		private boolean backupplugins;
		private List<String> otherfolders;
		private List<String> excludefolders;
		private int maxbackups;
		private boolean zip;
		private VirtualFileSystem vfs;

		private int allset;
		private boolean created;

		private Builder() {
		}

		public Builder setBackupPath(String backuppath) {
			check();
			this.backuppath = backuppath;
			allset |= 1;
			return this;
		}

		public Builder setWorldList(List<String> worlds) {
			check();
			this.worlds = new ArrayList<String>(worlds);
			allset |= 2;
			return this;
		}

		public Builder setBackupPlugins(boolean backupplugins) {
			check();
			this.backupplugins = backupplugins;
			allset |= 4;
			return this;
		}

		public Builder setOtherFolders(List<String> otherfoldes) {
			check();
			this.otherfolders = new ArrayList<String>(otherfoldes);
			allset |= 8;
			return this;
		}

		public Builder setExcludedFolders(List<String> excludedfolders) {
			check();
			this.excludefolders = new ArrayList<String>(excludedfolders);
			allset |= 16;
			return this;
		}

		public Builder setMaxBackupNumber(int max) {
			check();
			this.maxbackups = max;
			allset |= 32;
			return this;
		}

		public Builder setZip(boolean zip) {
			check();
			this.zip = zip;
			allset |= 64;
			return this;
		}

		public Builder setVFS(VirtualFileSystem vfs) {
			check();
			this.vfs = vfs;
			allset |= 128;
			return this;
		}

		public VirtualBackupManager create() {
			check();
			if (allset != 255) {
				throw new IllegalArgumentException("Not all options are set");
			}
			created = true;
			return new VirtualBackupManager(backuppath, worlds, backupplugins, otherfolders, excludefolders, maxbackups, zip, vfs);
		}

		private void check() {
			if (created) {
				throw new IllegalArgumentException("Object already created");
			}
		}

	}

}
