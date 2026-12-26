package de.melanx.skyguis.permissions;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.minecraft.server.level.ServerPlayer;

/** Kept separate so a physical client never has to resolve LuckyPerms API classes. */
final class LuckPermsAccess {

    private LuckPermsAccess() {}

    static boolean has(ServerPlayer player, String node) {
        try {
            User user = LuckPermsProvider.get().getUserManager().getUser(player.getUUID());
            return user != null && user.getCachedData().getPermissionData().checkPermission(node).asBoolean();
        } catch (IllegalStateException ignored) {
            return false;
        }
    }
}
