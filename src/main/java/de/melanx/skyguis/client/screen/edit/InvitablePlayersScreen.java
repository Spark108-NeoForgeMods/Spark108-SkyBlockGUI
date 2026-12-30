package de.melanx.skyguis.client.screen.edit;

import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.client.screen.base.list.PlayerListScreen;
import de.melanx.skyguis.client.screen.notification.YouSureScreen;
import de.melanx.skyguis.util.ComponentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import ru.spark108.skyblock.data.SkyblockSavedData;
import ru.spark108.skyblock.data.Team;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class InvitablePlayersScreen extends PlayerListScreen {

    private final Team team;
    private Button inviteButton;

    public InvitablePlayersScreen(Team team, BaseScreen prev) {
        super(Component.literal(team.getName()), InvitablePlayersScreen.getInvitablePlayers(team), prev);
        this.team = team;
    }

    @Override
    protected void addActions() {
        this.inviteButton = this.action(10, 142, ComponentBuilder.text("invite"), () -> {
            Set<UUID> inviteIds = this.selectedPlayers();
            this.minecraft.pushGuiLayer(new YouSureScreen(this, ComponentBuilder.text("you_sure_invite", inviteIds.size()), () -> {
                SkyGUIs.getNetwork().handleInvitePlayers(this.team.getName(), inviteIds);
                this.minecraft.setScreen(new InvitablePlayersScreen(this.team, this.previous));
            }));
        });
        this.addBack(156);
    }

    @Override
    protected void updateActions(int count) {
        this.inviteButton.active = count > 0;
    }

    private static Set<UUID> getInvitablePlayers(Team team) {
        Set<UUID> ids = new HashSet<>();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            return ids;
        }

        SkyblockSavedData data = SkyblockSavedData.get(level);
        for (UUID id : player.connection.getOnlinePlayerIds()) {
            if (!data.hasPlayerTeam(id) && !data.hasInviteFrom(team, id) && !team.policy().banned().contains(id)) {
                ids.add(id);
            }
        }

        return ids;
    }
}
