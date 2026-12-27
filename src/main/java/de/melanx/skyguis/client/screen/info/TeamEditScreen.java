package de.melanx.skyguis.client.screen.info;

import ru.spark108.skyblock.client.SizeableCheckbox;
import ru.spark108.skyblock.config.common.TemplatesConfig;
import ru.spark108.skyblock.data.Team;
import ru.spark108.skyblock.data.SkyMeta;
import ru.spark108.skyblock.permissions.PermissionManager;
import ru.spark108.skyblock.data.SkyblockSavedData;
import de.melanx.skyguis.permissions.PermissionBridge;
import ru.spark108.skyblock.util.RandomUtility;
import ru.spark108.skyblock.util.SkyComponents;
import ru.spark108.skyblock.util.WorldUtil;
import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.client.screen.edit.EditSpawnsScreen;
import de.melanx.skyguis.client.screen.edit.InvitablePlayersScreen;
import de.melanx.skyguis.client.screen.edit.JoinRequestsScreen;
import de.melanx.skyguis.client.screen.edit.TeamPlayersScreen;
import de.melanx.skyguis.client.screen.notification.YouSureScreen;
import de.melanx.skyguis.client.widget.ValidatingEditBox;
import de.melanx.skyguis.network.handler.EditSpawns;
import de.melanx.skyguis.util.ComponentBuilder;
import de.melanx.skyguis.util.TextHelper;
import de.melanx.skyguis.util.ToggleButtons;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public class TeamEditScreen extends BaseScreen {

    private static final Component SPAWNS = ComponentBuilder.text("spawns");
    private static final Component MEMBERS = ComponentBuilder.text("members");
    private static final Component REQUESTS = ComponentBuilder.text("requests");
    private static final Component ADD = ComponentBuilder.text("add");
    private static final Component REMOVE = ComponentBuilder.text("remove");
    private static final Component SHOW = ComponentBuilder.text("show");
    private static final Component INVITE = ComponentBuilder.text("invite");
    private static final Component DELETE = ComponentBuilder.button("delete_team");
    private static final Component ALLOW_VISITS = ComponentBuilder.text("allow_visits");
    private static final Component ALLOW_REQUESTS = ComponentBuilder.text("allow_requests");
    private static final MutableComponent VISIT_BASE = ComponentBuilder.button("allow_visits").append(Component.literal(" "));
    private static final MutableComponent REQUEST_BASE = ComponentBuilder.button("allow_requests").append(Component.literal(" "));

    private static final Component ALLOWED = ComponentBuilder.text("allowed").withStyle(ChatFormatting.GREEN);
    private static final Component DISALLOWED = ComponentBuilder.text("disallowed").withStyle(ChatFormatting.RED);

    private static final int LEFT_PADDING = 10;
    private static final int CHECKBOX_X = LEFT_PADDING + Math.max(TextHelper.stringLength(ALLOW_VISITS), TextHelper.stringLength(ALLOW_REQUESTS));

    private Team team;
    private final BaseScreen prev;
    private final Random random;
    private ValidatingEditBox posBox;
    private Button addButton;
    private Button removeButton;
    private boolean posValid;

    public TeamEditScreen(Team team, BaseScreen prev) {
        super(Component.literal(team.getName()), 245, 237);
        this.team = team;
        this.prev = prev;
        this.random = new Random();
    }

    @Override
    protected void init() {
        var player = this.minecraft.player;
        Team latest = SkyblockSavedData.get(player.level()).getTeam(this.team.getId());
        if (latest != null) this.team = latest;
        boolean canEdit = PermissionBridge.canManage(player, this.team, PermissionBridge.Node.SETTINGS);
        this.addRenderableWidget(Button.builder(SHOW, button -> {
                    assert this.minecraft.player != null;
                    if (!this.team.getPossibleSpawns().isEmpty()) {
                        this.minecraft.player.sendSystemMessage(SkyComponents.INFO_SHOW_TEAM_SPAWNS.apply(this.team.getName()));
                    }

                    for (TemplatesConfig.Spawn spawn : this.team.getPossibleSpawns()) {
                        BlockPos pos = spawn.pos();
                        double posX = pos.getX() + 0.5D;
                        double posY = pos.getY() + 0.5D;
                        double posZ = pos.getZ() + 0.5D;

                        // [Vanilla copy]
                        // net.minecraft.client.multiplayer.ClientPacketListener#handleParticleEvent(ClientboundLevelParticlesPacket)
                        for (int i = 0; i < 10; i++) {
                            double offsetX = this.random.nextGaussian() * 0.1;
                            double offsetY = this.random.nextGaussian() * 0.1;
                            double offsetZ = this.random.nextGaussian() * 0.1;
                            double speedX = this.random.nextGaussian() * 10;
                            double speedY = this.random.nextGaussian() * 10;
                            double speedZ = this.random.nextGaussian() * 10;

                            //noinspection ConstantConditions
                            this.minecraft.level.addParticle(ParticleTypes.HAPPY_VILLAGER, false,
                                    posX + offsetX,
                                    posY + offsetY,
                                    posZ + offsetZ,
                                    speedX, speedY, speedZ);
                        }

                        this.minecraft.player.sendSystemMessage(Component.literal(" - ").append(RandomUtility.getFormattedPos(pos)));
                    }
                    this.onClose();
                })
                .bounds(this.x(LEFT_PADDING), this.y(36), 70, 20)
                .build());

        CycleButton<WorldUtil.SpawnDirection> directionButton = this.addRenderableWidget(CycleButton.builder(TeamEditScreen::componentFromDirection)
                .withValues(WorldUtil.SpawnDirection.values())
                .withInitialValue(WorldUtil.SpawnDirection.SOUTH)
                .displayOnlyValue()
                .create(this.x(160), this.y(59), 70, 20, Component.empty()));

        this.addButton = this.addRenderableWidget(Button.builder(ADD, button -> {
                    BlockPos pos = this.getPos();
                    if (this.posValid && pos != null) {
                        SkyGUIs.getNetwork().handleEditSpawns(this.team.getId(), EditSpawns.Type.ADD, pos, directionButton.getValue());
                    }
                })
                .bounds(this.x(85), this.y(36), 70, 20)
                .build());

        this.removeButton = this.addRenderableWidget(Button.builder(REMOVE, button -> Minecraft.getInstance().setScreen(new EditSpawnsScreen(this.team, this)))
                .tooltip(Tooltip.create(BaseScreen.OPEN_NEW_SCREEN))
                .bounds(this.x(160), this.y(36), 70, 20)
                .build());

        // The pos box needs to be initialized after the other widgets
        // Otherwise, it will crash since EditBox#setValue will result in a call of TeamEditScreen#updatePositionValidation which requires the widgets being not null
        //noinspection ConstantConditions
        Vec3 pos = Minecraft.getInstance().player.position();
        String posStr = (int) pos.x + " " + (int) pos.y + " " + (int) pos.z;
        this.posBox = new ValidatingEditBox(this.font, this.x(LEFT_PADDING), this.y(60), 145, 18, Component.literal(posStr), this::updatePositionValidation);
        this.posBox.setValue(posStr);
        this.posBox.setMaxLength(Short.MAX_VALUE);
        this.addRenderableWidget(this.posBox);

        this.addRenderableWidget(Button.builder(SHOW, button -> Minecraft.getInstance().setScreen(new TeamPlayersScreen(this.team, this)))
                .bounds(this.x(LEFT_PADDING), this.y(96), 68, 20)
                .build());

        Button invite = this.addRenderableWidget(Button.builder(INVITE, button -> Minecraft.getInstance().setScreen(new InvitablePlayersScreen(this.team, this)))
                .bounds(this.x(83), this.y(96), 68, 20)
                .build());

        invite.active = PermissionBridge.canManage(player, this.team, PermissionBridge.Node.INVITES);

        Button requests = this.addRenderableWidget(Button.builder(REQUESTS, button -> Minecraft.getInstance().setScreen(new JoinRequestsScreen(this.team, this)))
                .bounds(this.x(156), this.y(96), 74, 20)
                .build());

        requests.active = PermissionBridge.canManage(player, this.team, PermissionBridge.Node.JOIN_REQUESTS);

        this.addRenderableWidget(new SizeableCheckbox(this.x(CHECKBOX_X + 5), this.y(121), 10, this.team.allowsVisits(), VISIT_BASE.copy().append(this.team.allowsVisits() ? ALLOWED : DISALLOWED), (checkbox, value) -> ToggleButtons.toggleState(TeamEditScreen.this.team, checkbox, VISIT_BASE, ToggleButtons.Type.VISITS))).active = canEdit;

        this.addRenderableWidget(new SizeableCheckbox(this.x(CHECKBOX_X + 5), this.y(135), 10, this.team.allowsJoinRequests(), REQUEST_BASE.copy().append(this.team.allowsJoinRequests() ? ALLOWED : DISALLOWED), (checkbox, value) -> ToggleButtons.toggleState(TeamEditScreen.this.team, checkbox, REQUEST_BASE, ToggleButtons.Type.JOIN_REQUEST))).active = canEdit;

        this.addRenderableWidget(Button.builder(ComponentBuilder.text("protection.territory"), b ->
                        this.minecraft.setScreen(new IslandScreen(this.team, this, IslandScreen.Tab.TERRITORY)))
                .bounds(this.x(LEFT_PADDING), this.y(154), 111, 20).build());
        this.addRenderableWidget(Button.builder(ComponentBuilder.text("protection.settings"), b ->
                        this.minecraft.setScreen(new IslandScreen(this.team, this, IslandScreen.Tab.SETTINGS)))
                .bounds(this.x(125), this.y(154), 111, 20).build());

        if (this.team.hasPlayer(Minecraft.getInstance().player)) {
            Button leaveButton = this.addRenderableWidget(Button.builder(ComponentBuilder.button("leave_team"), button -> {
                        Minecraft.getInstance().pushGuiLayer(
                                new YouSureScreen(this, List.of(ComponentBuilder.text("you_sure_leave0"), ComponentBuilder.text("you_sure_leave1")), () -> {
                                    SkyGUIs.getNetwork().leaveTeam(Minecraft.getInstance().player);
                                }));
                    })
                    .bounds(this.x(LEFT_PADDING), this.y(178), 111, 20)
                    .build());
            leaveButton.active = !this.team.policy().isOwner(player.getUUID())
                    && PermissionBridge.INSTANCE.hasPermission(player, PermissionManager.Permission.TEAM_LEAVE);
            if (this.team.policy().isOwner(player.getUUID())) {
                leaveButton.setTooltip(Tooltip.create(ComponentBuilder.text("protection.owner_leave")));
            }
        }

        if (!this.team.hasPlayer(Minecraft.getInstance().player) && PermissionBridge.INSTANCE.mayBypassLimitation(Minecraft.getInstance().player)) {
            this.addRenderableWidget(Button.builder(ComponentBuilder.text("visit_team"), button -> SkyGUIs.getNetwork().teleportToTeam(this.team, SkyMeta.TeleportType.VISIT))
                    .bounds(this.x(LEFT_PADDING), this.y(178), 111, 20)
                    .build()).active = PermissionBridge.canVisit(player, this.team);
        }

        if (PermissionBridge.canManage(player, this.team, PermissionBridge.Node.DELETE)) {
            this.addRenderableWidget(Button.builder(DELETE, button -> Minecraft.getInstance().pushGuiLayer(
                            new YouSureScreen(this, List.of(
                                    ComponentBuilder.text("you_sure_delete0").append(" «" + this.team.getName() + "»?"),
                                    ComponentBuilder.text("you_sure_delete1")
                            ), () -> SkyGUIs.getNetwork().deleteTeam(this.team))))
                    .bounds(this.x(125), this.y(178), 111, 20)
                    .build());
        }

        this.addRenderableWidget(Button.builder(PREV_SCREEN_COMPONENT, button -> Minecraft.getInstance().setScreen(this.prev))
                .bounds(this.x(LEFT_PADDING), this.y(this.ySize - 30), 226, 20)
                .build());

        if (!PermissionBridge.canManage(this.minecraft.player, this.team, PermissionBridge.Node.EDIT_SPAWNS)) {
            this.addButton.active = false;
            this.removeButton.active = false;
        }
    }

    private static Component componentFromDirection(WorldUtil.SpawnDirection direction) {
        return switch (direction) {
            case NORTH -> ComponentBuilder.text("north");
            case SOUTH -> ComponentBuilder.text("south");
            case EAST -> ComponentBuilder.text("east");
            case WEST -> ComponentBuilder.text("west");
        };
    }

    @Override
    public void renderBackground(@Nonnull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTitle(guiGraphics);

        guiGraphics.drawString(this.font, SPAWNS, this.x(LEFT_PADDING), this.y(24), Color.DARK_GRAY.getRGB(), false);
        guiGraphics.drawString(this.font, MEMBERS, this.x(LEFT_PADDING), this.y(84), Color.DARK_GRAY.getRGB(), false);
        guiGraphics.drawString(this.font, ALLOW_VISITS, this.x(LEFT_PADDING), this.y(123), Color.DARK_GRAY.getRGB(), false);
        guiGraphics.drawString(this.font, ALLOW_REQUESTS, this.x(LEFT_PADDING), this.y(137), Color.DARK_GRAY.getRGB(), false);

        this.posBox.updateOutlineRendering(this.addButton.isHovered);
    }

    private void updatePositionValidation() {
        String posBoxValue = this.posBox.getValue();
        String[] args = posBoxValue.split(" ");
        //noinspection ConstantConditions
        this.posValid = args.length == 3
                && Arrays.stream(args).allMatch(s -> {
            try {
                Integer.parseInt(s);
            } catch (NumberFormatException e) {
                return false;
            }
            return true;
        })
                && Integer.parseInt(args[1]) >= Minecraft.getInstance().level.getMinBuildHeight()
                && Integer.parseInt(args[1]) < Minecraft.getInstance().level.getMaxBuildHeight()
                && !this.team.getPossibleSpawns().stream().map(TemplatesConfig.Spawn::pos).collect(Collectors.toSet()).contains(new BlockPos(Integer.parseInt(args[0]), Integer.parseInt(args[1]), Integer.parseInt(args[2])));

        if (this.posValid) {
            this.posBox.setValid();
            if (PermissionBridge.canManage(this.minecraft.player, this.team, PermissionBridge.Node.EDIT_SPAWNS)) {
                this.addButton.active = true;
                this.removeButton.active = true;
            }
        } else {
            this.posBox.setInvalid();
            this.addButton.active = false;
            this.removeButton.active = false;
        }
    }

    @Nullable
    private BlockPos getPos() {
        if (this.posValid) {
            String value = this.posBox.getValue();
            String[] args = value.split(" ");
            int x = Integer.parseInt(args[0]);
            int y = Integer.parseInt(args[1]);
            int z = Integer.parseInt(args[2]);

            return new BlockPos(x, y, z);
        }

        return null;
    }
}
