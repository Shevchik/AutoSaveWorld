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

public class FactionsDataProvider extends DataProvider {

	private static final String PLUGIN = "Factions";

	public FactionsDataProvider(World world) throws Throwable {
		super(world);
	}

	@Override
	protected void init() throws Throwable {
		if (Reflect.hasPluginClass(PLUGIN, "com.massivecraft.factions.entity.BoardColl")) {
			initMassive();
		} else if (Reflect.hasPluginClass(PLUGIN, "dev.kitteh.factions.Board")) {
			initUUID(Reflect.callStatic(Reflect.pluginClass(PLUGIN, "dev.kitteh.factions.Factions"), "factions"), Reflect.callStatic(Reflect.pluginClass(PLUGIN, "dev.kitteh.factions.Board"), "board"), "all", "allClaims");
		} else {
			initUUID(Reflect.callStatic(Reflect.pluginClass(PLUGIN, "com.massivecraft.factions.Factions"), "getInstance"), Reflect.callStatic(Reflect.pluginClass(PLUGIN, "com.massivecraft.factions.Board"), "getInstance"), "getAllFactions", "getAllClaims");
		}
	}

	private void initMassive() throws ClassNotFoundException {
		Object board = Reflect.callStatic(Reflect.pluginClass(PLUGIN, "com.massivecraft.factions.entity.BoardColl"), "get");
		Object factions = Reflect.callStatic(Reflect.pluginClass(PLUGIN, "com.massivecraft.factions.entity.FactionColl"), "get");
		for (Object faction : Reflect.<Collection<Object>>call(factions, "getAll")) {
			for (Object chunk : Reflect.<Collection<Object>>call(board, "getChunks", faction)) {
				if (Reflect.<String>call(chunk, "getWorld").equalsIgnoreCase(world.getName())) {
					addChunkAtCoord(Reflect.<Integer>call(chunk, "getChunkX"), Reflect.<Integer>call(chunk, "getChunkZ"));
				}
			}
		}
	}

	private void initUUID(Object factions, Object board, String allFactions, String allClaims) {
		for (Object faction : Reflect.<Collection<Object>>call(factions, allFactions)) {
			for (Object claim : Reflect.<Collection<Object>>call(board, allClaims, faction)) {
				boolean modern = Reflect.hasMethod(claim.getClass(), "worldName");
				if (Reflect.<String>call(claim, modern ? "worldName" : "getWorldName").equalsIgnoreCase(world.getName())) {
					addChunkAtCoord(Reflect.<Number>call(claim, modern ? "x" : "getX").intValue(), Reflect.<Number>call(claim, modern ? "z" : "getZ").intValue());
				}
			}
		}
	}

}
