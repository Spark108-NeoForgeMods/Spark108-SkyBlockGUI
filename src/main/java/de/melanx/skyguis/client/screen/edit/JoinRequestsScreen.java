package de.melanx.skyguis.client.screen.edit;

import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.client.screen.base.list.PlayerListScreen;
import de.melanx.skyguis.util.ComponentBuilder;
import net.minecraft.client.gui.components.Button;
import ru.spark108.skyblock.data.Team;

public class JoinRequestsScreen extends PlayerListScreen {

    private final Team team;
    private Button acceptButton;
    private Button denyButton;

    public JoinRequestsScreen(Team team, BaseScreen prev) {
        super(ComponentBuilder.text("requests"), team.getJoinRequests(), prev);
        this.team = team;
    }

    @Override
    protected void addActions() {
        this.acceptButton = this.action(10, 92, ComponentBuilder.button("accept"), () -> this.submit(true));
        this.denyButton = this.action(106, 92, ComponentBuilder.button("deny"), () -> this.submit(false));
        this.addBack(202);
    }

    private void submit(boolean accept) {
        SkyGUIs.getNetwork().handleJoinRequests(this.team.getId(), this.selectedPlayers(), accept);
        this.minecraft.setScreen(this.previous);
    }

    @Override
    protected void updateActions(int count) {
        this.acceptButton.active = count > 0;
        this.denyButton.active = count > 0;
    }
}
