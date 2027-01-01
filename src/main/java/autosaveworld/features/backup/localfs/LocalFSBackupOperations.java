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

package autosaveworld.features.backup.localfs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.BackupSource;
import autosaveworld.features.backup.BackupUtils;
import autosaveworld.features.backup.utils.FileCopy;
import autosaveworld.features.backup.utils.ZipUtils;
import autosaveworld.utils.FileUtils;

public class LocalFSBackupOperations {

	private static final String INCOMPLETE_PREFIX = "incomplete-";

	private final boolean zip;
	private final File backupsfolder;

	public LocalFSBackupOperations(boolean zip, String extpath) {
		this.zip = zip;
		this.backupsfolder = new File(extpath, "backups").toPath().toAbsolutePath().normalize().toFile();
	}

	public void backup(String category, BackupSource source, int maxBackupsCount, String timestamp) {
		MessageLogger.debug("Backuping folder " + source.getFolder());
		try {
			File destfolder = FileUtils.buildFile(backupsfolder, category, source.getName());
			File incomplete = prepare(destfolder, timestamp + (zip ? ".zip" : ""));
			List<String> excludes = new ArrayList<String>(source.getExcludes());
			excludes.add(backupsfolder.getPath());
			try {
				int copied = zip ?
					ZipUtils.zipFolder(source.getFolder(), source.getName(), incomplete, excludes) :
					copyDirectory(source.getFolder(), source.getFolder(), incomplete, excludes);
				if (copied == 0) {
					throw new IOException("No files were copied");
				}
				finish(destfolder, incomplete, maxBackupsCount);
			} catch (IOException e) {
				FileUtils.deleteDirectory(incomplete);
				throw e;
			}
			MessageLogger.debug("Backuped folder " + source.getFolder());
		} catch (IOException e) {
			MessageLogger.exception("Failed to backup folder " + source.getFolder() + ", old backups are kept", e);
		}
	}

	public void backupFile(String category, File file, int maxBackupsCount) {
		try {
			File destfolder = new File(backupsfolder, category);
			File incomplete = prepare(destfolder, file.getName());
			try {
				Files.copy(file.toPath(), incomplete.toPath());
				finish(destfolder, incomplete, maxBackupsCount);
			} catch (IOException e) {
				FileUtils.deleteDirectory(incomplete);
				throw e;
			}
		} catch (IOException e) {
			MessageLogger.exception("Failed to backup file " + file + ", old backups are kept", e);
		}
	}

	private static File prepare(File destfolder, String name) throws IOException {
		destfolder.mkdirs();
		for (File file : FileUtils.safeListFiles(destfolder)) {
			if (file.getName().startsWith(INCOMPLETE_PREFIX)) {
				FileUtils.deleteDirectory(file);
			}
		}
		return new File(destfolder, INCOMPLETE_PREFIX + name);
	}

	private static void finish(File destfolder, File incomplete, int maxBackupsCount) throws IOException {
		Files.move(incomplete.toPath(), new File(destfolder, incomplete.getName().substring(INCOMPLETE_PREFIX.length())).toPath());
		for (String old : BackupUtils.findBackupsToDelete(Arrays.asList(FileUtils.safeList(destfolder)), maxBackupsCount)) {
			MessageLogger.debug("Deleting oldest backup " + old);
			FileUtils.deleteDirectory(new File(destfolder, old));
		}
	}

	private static int copyDirectory(File source, File current, File target, List<String> excludes) throws IOException {
		int copied = 0;
		target.mkdirs();
		for (File child : FileUtils.safeListFiles(current)) {
			if (BackupUtils.isSkipped(child) || BackupUtils.isExcluded(excludes, source, child)) {
				continue;
			}
			File childTarget = new File(target, child.getName());
			if (child.isDirectory()) {
				copied += copyDirectory(source, child, childTarget, excludes);
			} else if (copyFile(child, childTarget)) {
				copied++;
			}
		}
		return copied;
	}

	private static boolean copyFile(File source, final File target) throws IOException {
		final OutputStream[] out = new OutputStream[1];
		boolean success = false;
		try {
			success = FileCopy.copy(source, new FileCopy.Target() {
				@Override
				public OutputStream open() throws IOException {
					out[0] = new FileOutputStream(target);
					return out[0];
				}
			});
		} finally {
			if (out[0] != null) {
				out[0].close();
			}
			if (!success) {
				target.delete();
			}
		}
		return success;
	}

}
