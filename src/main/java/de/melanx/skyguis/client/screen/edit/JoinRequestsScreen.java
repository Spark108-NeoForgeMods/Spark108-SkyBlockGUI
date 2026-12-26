package de.melanx.skyguis.client.screen.edit;

import com.mojang.authlib.GameProfile;
import de.melanx.skyblockbuilder.client.SizeableCheckbox;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.client.screen.base.list.PlayerListScreen;
import de.melanx.skyguis.util.ComponentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class JoinRequestsScreen extends PlayerListScreen {

    private final Team team;
    private final BaseScreen prev;
    private Button acceptButton;
    private Button denyButton;
    private Checkbox selectAll;
    private int selectedAmount;

    public JoinRequestsScreen(Team team, BaseScreen prev) {
        super(ComponentBuilder.text("requests"), team.getJoinRequests(), 200, 230,
                new ScrollbarInfo(180, 10, 210), new RenderAreaInfo(10, 50, 160));
        this.team = team;
        this.prev = prev;
    }

    @Override
    protected void init() {
        this.acceptButton = this.addRenderableWidget(Button.builder(ComponentBuilder.button("accept"), button -> this.submit(true))
                .bounds(this.x(10), this.y(200), 48, 20).build());
        this.denyButton = this.addRenderableWidget(Button.builder(ComponentBuilder.button("deny"), button -> this.submit(false))
                .bounds(this.x(62), this.y(200), 48, 20).build());
        this.addRenderableWidget(Button.builder(PREV_SCREEN_COMPONENT, button -> Minecraft.getInstance().setScreen(this.prev))
                .bounds(this.x(114), this.y(200), 58, 20).build());
        this.selectAll = this.addRenderableWidget(new SizeableCheckbox(this.x(9), this.y(32), 14, false, SELECT_ALL,
                (checkbox, value) -> this.selectAll(value)));
        super.init();
        this.updateButtons();
    }

    private void submit(boolean accept) {
        Set<UUID> ids = this.getSelectedValues().stream().map(GameProfile::getId).collect(Collectors.toSet());
        SkyGUIs.getNetwork().handleJoinRequests(this.team.getId(), ids, accept);
        Minecraft.getInstance().setScreen(this.prev);
    }

    private void updateButtons() {
        Set<GameProfile> selected = this.getSelectedValues();
        this.acceptButton.active = !selected.isEmpty();
        this.denyButton.active = !selected.isEmpty();
        this.selectAll.selected = this.allSelected();
        this.selectedAmount = selected.size();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean result = super.mouseClicked(mouseX, mouseY, button);
        this.updateButtons();
        return result;
    }

    @Override
    public void renderBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(this.font, ComponentBuilder.text("selected_amount", this.selectedAmount), this.x(28), this.y(35), Color.DARK_GRAY.getRGB(), false);
    }
}
