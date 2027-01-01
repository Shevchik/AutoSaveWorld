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

package autosaveworld.features.backup;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import autosaveworld.utils.FileUtils;
import autosaveworld.utils.StringUtils;

public class BackupUtils {

	private static final Pattern BACKUP_NAME = Pattern.compile("\\d{4}(-\\d{2}){5}(\\.zip)?");

	public static List<String> findBackupsToDelete(Collection<String> names, int maxBackups) {
		if (maxBackups <= 0) {
			return Collections.emptyList();
		}
		List<String> backups = findBackups(names);
		return new ArrayList<String>(backups.subList(0, Math.max(0, backups.size() - maxBackups)));
	}

	public static List<String> findBackups(Collection<String> names) {
		List<String> backups = new ArrayList<String>();
		for (String name : names) {
			if (BACKUP_NAME.matcher(name).matches()) {
				backups.add(name);
			}
		}
		Collections.sort(backups);
		return backups;
	}

	public static boolean isExcluded(List<String> excludelist, File source, File file) {
		if (excludelist.isEmpty()) {
			return false;
		}
		if (isFolderExcluded(excludelist, file.getPath())) {
			return true;
		}
		String relative = file.getPath().substring(source.getPath().length());
		return isFolderExcluded(excludelist, source.getName() + relative);
	}

	public static boolean isFolderExcluded(List<String> excludelist, String folderPath) {
		String folderName = FileUtils.getAbsoluteFileName(folderPath);
		for (String excludedFolder : excludelist) {
			if (excludedFolder.endsWith("*")) {
				String excludedFolderName = FileUtils.getAbsoluteFileName(StringUtils.eraseRight(excludedFolder, 1));
				if (folderName.startsWith(excludedFolderName)) {
					return true;
				}
			} else {
				if (folderName.equals(FileUtils.getAbsoluteFileName(excludedFolder))) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isSkipped(File file) {
		return file.getName().equals("session.lock");
	}

}
