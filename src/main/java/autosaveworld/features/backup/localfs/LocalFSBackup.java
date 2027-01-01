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
import java.text.SimpleDateFormat;

import autosaveworld.config.AutoSaveWorldConfig;
import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.GlobalConstants;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.Backup;
import autosaveworld.features.backup.BackupSource;

public class LocalFSBackup extends Backup {

	public LocalFSBackup() {
		super("Local FileSystem");
	}

	@Override
	public void performBackup() {
		AutoSaveWorldConfig config = AutoSaveWorld.getInstance().getMainConfig();

		for (String extpath : config.backupLFSExtFolders) {

			LocalFSBackupOperations bo = new LocalFSBackupOperations(config.backupLFSZipEnabled, extpath);

			String timestamp = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss").format(System.currentTimeMillis());

			MessageLogger.debug("Backuping Worlds");
			for (BackupSource source : BackupSource.fromWorlds(config.backupLFSBackupWorldsList, config.backupLFSExcludeFolders)) {
				bo.backup("worlds", source, config.backupLFSMaxNumberOfWorldsBackups, timestamp);
			}
			MessageLogger.debug("Backuped Worlds");

			if (config.backupLFSPluginsFolder) {
				MessageLogger.debug("Backuping plugins");
				bo.backup("", new BackupSource(GlobalConstants.getPluginsFolder(), "plugins", config.backupLFSExcludeFolders), config.backupLFSMaxNumberOfPluginsBackups, timestamp);
				MessageLogger.debug("Backuped plugins");
			}

			if (!config.backupLFSOtherFolders.isEmpty()) {
				MessageLogger.debug("Backuping other folders");
				for (String folder : config.backupLFSOtherFolders) {
					bo.backup("others", BackupSource.fromFolder(folder, config.backupLFSExcludeFolders), config.backupLFSMaxNumberOfOtherBackups, timestamp);
				}
				MessageLogger.debug("Backuped other folders");
			}

			File luckperms = AutoSaveWorld.getInstance().getBackupThread().getLuckPermsBackup();
			if (luckperms != null) {
				bo.backupFile("luckperms", luckperms, config.backupLuckPermsMaxNumberOfBackups);
			}

		}
	}

}
