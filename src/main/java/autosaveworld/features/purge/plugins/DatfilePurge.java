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

package autosaveworld.features.purge.plugins;

import java.io.File;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.purge.ActivePlayersList;
import autosaveworld.features.purge.DataPurge;
import autosaveworld.utils.WorldPaths;

public class DatfilePurge extends DataPurge {

	public DatfilePurge(ActivePlayersList activeplayerslist) {
		super("Player data files", activeplayerslist);
	}

	@Override
	public void doPurge() {
		File root = WorldPaths.getRoot(Bukkit.getWorlds().get(0));
		File playersdatfolder = WorldPaths.getPlayerDataFolder(root);
		File playersstatsfolder = WorldPaths.getPlayerStatsFolder(root);
		for (OfflinePlayer player : activeplayerslist.getAllPlayers()) {
			if (!activeplayerslist.isActiveUUID(player.getUniqueId())) {
				String uuid = player.getUniqueId().toString();
				MessageLogger.debug(uuid + " is inactive. Removing dat file");
				boolean deleted = new File(playersdatfolder, uuid + ".dat").delete();
				deleted |= new File(playersdatfolder, uuid + ".dat_old").delete();
				deleted |= new File(playersstatsfolder, uuid + ".json").delete();
				if (deleted) {
					incDeleted();
				}
			}
		}
	}

}
