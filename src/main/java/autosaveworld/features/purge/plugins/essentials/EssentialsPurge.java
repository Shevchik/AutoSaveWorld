package autosaveworld.features.purge.plugins.essentials;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.purge.ActivePlayersList;
import autosaveworld.features.purge.DataPurge;
import autosaveworld.utils.Reflect;

public class EssentialsPurge extends DataPurge {

	public EssentialsPurge(ActivePlayersList activeplayerslist) {
		super("Essentials", activeplayerslist);
	}

	@Override
	public void doPurge() {
		Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
		boolean modern = Reflect.hasMethod(essentials.getClass(), "getUsers");
		Object users = Reflect.call(essentials, modern ? "getUsers" : "getUserMap");
		Collection<UUID> uuids = Reflect.call(users, modern ? "getAllUserUUIDs" : "getAllUniqueUsers");
		for (UUID uuid : new ArrayList<UUID>(uuids)) {
			if (!activeplayerslist.isActiveUUID(uuid)) {
				Object user = Reflect.call(users, modern ? "loadUncachedUser" : "getUser", uuid);
				if (user == null) {
					continue;
				}
				MessageLogger.debug("Essentials user "+uuid+" is inactive. Removing entry and file.");
				Reflect.call(user, "reset");
				incDeleted();
			}
		}
	}

}
