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

import org.bukkit.World;

import autosaveworld.utils.Reflect;

public class TownyDataProvider extends DataProvider {

	private static final String PLUGIN = "Towny";

	public TownyDataProvider(World world) throws Throwable {
		super(world);
	}

	@Override
	protected void init() throws Throwable {
		int size = Reflect.<Integer>callStatic(Reflect.pluginClass(PLUGIN, "com.palmergames.bukkit.towny.TownySettings"), "getTownBlockSize");
		Object api = Reflect.callStatic(Reflect.pluginClass(PLUGIN, "com.palmergames.bukkit.towny.TownyAPI"), "getInstance");
		for (Object townblock : Reflect.<Collection<Object>>call(api, "getTownBlocks")) {
			if (!Reflect.<Boolean>call(townblock, "hasTown") || !Reflect.<String>call(Reflect.call(townblock, "getWorld"), "getName").equalsIgnoreCase(world.getName())) {
				continue;
			}
			int x = Reflect.<Integer>call(townblock, "getX") * size;
			int z = Reflect.<Integer>call(townblock, "getZ") * size;
			addChunksInBounds(x, z, x + size - 1, z + size - 1);
		}
	}

}
