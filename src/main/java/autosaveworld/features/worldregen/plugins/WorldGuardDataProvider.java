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

import org.bukkit.World;

import autosaveworld.features.purge.plugins.wg.WEHook;
import autosaveworld.features.purge.plugins.wg.WGHook;
import autosaveworld.utils.Reflect;

public class WorldGuardDataProvider extends DataProvider {

	public WorldGuardDataProvider(World world) throws Throwable {
		super(world);
	}

	@Override
	protected void init() {
		for (Object region : WGHook.getRegions(WGHook.getRegionManager(world))) {
			if (region.getClass().getSimpleName().equals("GlobalProtectedRegion")) {
				continue;
			}
			Object min = Reflect.call(region, "getMinimumPoint");
			Object max = Reflect.call(region, "getMaximumPoint");
			addChunksInBounds(WEHook.getX(min), WEHook.getZ(min), WEHook.getX(max), WEHook.getZ(max));
		}
	}

}
