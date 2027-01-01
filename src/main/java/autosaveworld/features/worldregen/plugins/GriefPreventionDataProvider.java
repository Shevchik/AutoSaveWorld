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

package autosaveworld.features.worldregen.plugins;

import java.util.Collection;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;

public class GriefPreventionDataProvider extends DataProvider {

	public GriefPreventionDataProvider(World world) throws Throwable {
		super(world);
	}

	@Override
	protected void init() throws Throwable {
		Plugin plugin = Bukkit.getPluginManager().getPlugin("GriefPrevention");
		Object datastore = ReflectionUtils.getField(plugin.getClass(), "dataStore").get(plugin);
		for (Object claim : Reflect.<Collection<Object>>call(datastore, "getClaims")) {
			Location min = Reflect.call(claim, "getLesserBoundaryCorner");
			Location max = Reflect.call(claim, "getGreaterBoundaryCorner");
			if (world.equals(min.getWorld())) {
				addChunksInBounds(min.getBlockX(), min.getBlockZ(), max.getBlockX(), max.getBlockZ());
			}
		}
	}

}
