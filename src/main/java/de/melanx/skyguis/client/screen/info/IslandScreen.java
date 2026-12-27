package de.melanx.skyguis.client.screen.info;

import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.config.ClientConfig;
import de.melanx.skyguis.permissions.PermissionBridge;
import de.melanx.skyguis.util.ComponentBuilder;
import de.melanx.skyguis.util.TextHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import ru.spark108.skyblock.client.GameProfileCache;
import ru.spark108.skyblock.data.SkyblockSavedData;
import ru.spark108.skyblock.data.Team;
import ru.spark108.skyblock.protection.IslandPolicy;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Only the server changes island policy. The client always displays the last synchronized snapshot. */
final class IslandScreen extends BaseScreen {

    enum Tab { TERRITORY, SETTINGS, ACCESS }

    private static final List<List<String>> RULES = List.of(
            List.of("pvp", "explosions", "mob_griefing", "fire_spread", "hostile_spawns", "peaceful_spawns", "member_invites"),
            List.of("guest_doors", "guest_controls", "guest_pickup", "guest_drop", "guest_flight"),
            List.of("trusted_build", "trusted_containers", "trusted_machines", "trusted_entities", "trusted_buckets", "trusted_pickup", "trusted_drop")
    );
    private static final List<String> SECTIONS = List.of("island", "guests", "trusted");
    private static final List<String> LISTS = List.of("trusted", "banned", "transfer");
    private static final Pattern TARGET = Pattern.compile("[a-zA-Z0-9_]{3,16}|[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}");
    private static final int PAGE_SIZE = 4;
    private static final int TEXT_COLOR = Color.DARK_GRAY.getRGB();

    private final TeamEditScreen parent;
    private Team team;
    private Tab tab;
    private int section;
    private int page;
    private List<UUID> entries = List.of();
    private int pageCount;
    private int waitingTicks;
    private String input = "";

    IslandScreen(Team team, TeamEditScreen parent, Tab initialTab) {
        super(Component.literal(team.getName()), 292, 232);
        this.team = team;
        this.parent = parent;
        this.tab = initialTab;
    }

    private static MutableComponent label(String key, Object... args) {
        return ComponentBuilder.text("protection." + key, args);
    }

    private boolean canEdit() {
        var player = this.minecraft.player;
        return player != null && this.team.hasPlayer(player) && this.team.policy().isOwner(player.getUUID())
                && PermissionBridge.canManage(player, this.team, PermissionBridge.Node.SETTINGS);
    }

    @Override
    protected void init() {
        if (this.tab == Tab.ACCESS && !this.canEdit()) this.tab = Tab.TERRITORY;
        for (Tab target : Tab.values()) {
            Button button = this.button(10 + 92 * target.ordinal(), 25, 88, label(target.name().toLowerCase(Locale.ROOT)), () -> {
                this.tab = target;
                this.selectSection(0);
            });
            button.active = this.tab != target && (target != Tab.ACCESS || this.canEdit());
            if (target == Tab.ACCESS && !this.canEdit()) button.setTooltip(Tooltip.create(label("owner_only")));
        }
        if (this.tab != Tab.TERRITORY) {
            List<String> sections = this.tab == Tab.SETTINGS ? SECTIONS : LISTS;
            for (int i = 0; i < sections.size(); i++) {
                int target = i;
                this.button(10 + 92 * i, 47, 88, label(sections.get(i)), () -> this.selectSection(target)).active = this.section != i;
            }
        }
        if (this.tab == Tab.TERRITORY) {
            boolean ownIsland = this.team.hasPlayer(this.minecraft.player);
            this.button(10, 178, 134, label("show"), () -> this.showInGame("protection show"))
                    .active = ownIsland && this.team.policy().radius() > 0;
            this.button(148, 178, 134, label("limits"), () -> this.showInGame("limits")).active = ownIsland;
        }
        if (this.tab == Tab.SETTINGS) this.addSettings();
        if (this.tab == Tab.ACCESS) {
            this.addAccessControls();
            this.button(10, 204, 154, label("eject"), () -> this.confirm(label("confirm_eject"), "eject")).active = this.waitingTicks == 0;
        }
        this.button(this.tab == Tab.ACCESS ? 168 : 10, 204, this.tab == Tab.ACCESS ? 114 : 272, PREV_SCREEN_COMPONENT, this::onClose);
    }

    private Button button(int left, int top, int width, Component text, Runnable click) {
        return this.addRenderableWidget(Button.builder(text, b -> click.run())
                .bounds(this.x(left), this.y(top), width, 18).build());
    }

    private void selectSection(int index) {
        this.section = index;
        this.page = 0;
        this.input = "";
        this.rebuildWidgets();
    }

    private void addSettings() {
        var keys = RULES.get(this.section);
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            boolean value = this.team.policy().enabled(key);
            Button button = this.button(217, 69 + i * 19, 65,
                    label(value ? "on" : "off").withStyle(value ? ChatFormatting.GREEN : ChatFormatting.RED),
                    () -> this.send("toggle " + key));
            button.active = this.canEdit() && this.waitingTicks == 0;
            button.setTooltip(Tooltip.create(this.canEdit() ? label(key) : label("owner_only")));
        }
    }

    private void addAccessControls() {
        IslandPolicy policy = this.team.policy();
        var ids = switch (this.section) {
            case 0 -> policy.trusted();
            case 1 -> policy.banned();
            default -> this.team.getPlayers();
        };
        this.entries = ids.stream().filter(id -> !policy.isOwner(id))
                .sorted(Comparator.comparing(this::playerName, String.CASE_INSENSITIVE_ORDER)).toList();
        this.pageCount = Math.max(1, (this.entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        this.page = Math.min(this.page, this.pageCount - 1);
        if (this.section != 2) {
            var name = new EditBox(this.font, this.x(11), this.y(71), 179, 16, label("target"));
            name.setMaxLength(36);
            name.setHint(label("target"));
            Button add = this.button(195, 70, 87, label(this.section == 0 ? "trust" : "ban"), () -> {
                this.send((this.section == 0 ? "trust " : "ban ") + name.getValue().trim());
            });
            name.setResponder(value -> {
                this.input = value;
                add.active = this.waitingTicks == 0 && TARGET.matcher(value.trim()).matches();
            });
            name.setValue(this.input);
            this.addRenderableWidget(name);
        }
        for (int i = 0; i < PAGE_SIZE && this.page * PAGE_SIZE + i < this.entries.size(); i++) {
            UUID id = this.entries.get(this.page * PAGE_SIZE + i);
            String action = switch (this.section) {
                case 0 -> "untrust";
                case 1 -> "unban";
                default -> "transfer";
            };
            Button button = this.button(195, 94 + i * 19, 87, label(action), () -> {
                if (this.section == 2) this.confirm(label("confirm_transfer", this.playerName(id)), action + " " + id);
                else this.send(action + " " + id);
            });
            button.setTooltip(Tooltip.create(Component.literal(id.toString())));
            button.active = this.waitingTicks == 0;
        }
        if (this.pageCount > 1) {
            this.button(10, 178, 50, Component.literal("<"), () -> {
                this.page--;
                this.rebuildWidgets();
            }).active = this.page > 0;
            this.button(232, 178, 50, Component.literal(">"), () -> {
                this.page++;
                this.rebuildWidgets();
            }).active = this.page + 1 < this.pageCount;
        }
    }

    private void confirm(Component question, String command) {
        this.minecraft.setScreen(new ConfirmScreen(approved -> {
            this.minecraft.setScreen(this);
            if (approved) this.send(command);
        }, question, label("confirm_notice")));
    }

    private void showInGame(String command) {
        var player = this.minecraft.player;
        if (player == null || !this.team.hasPlayer(player)) return;
        this.minecraft.setScreen(null);
        player.connection.sendCommand("skyblock " + command);
    }

    private void send(String command) {
        var player = this.minecraft.player;
        if (player == null || this.waitingTicks != 0 || !this.canEdit()) return;
        Team current = SkyblockSavedData.get(player.level()).getTeamFromPlayer(player);
        if (current == null || !current.getId().equals(this.team.getId()) || !current.policy().isOwner(player.getUUID())) return;
        this.waitingTicks = 60;
        this.input = "";
        player.connection.sendCommand("skyblock protection " + command);
        SkyGUIs.getNetwork().updateSkyblockSavedData();
        this.rebuildWidgets();
    }

    @Override
    public void tick() {
        if (this.minecraft.level == null || this.minecraft.player == null) return;
        Team current = SkyblockSavedData.get(this.minecraft.level).getTeam(this.team.getId());
        if (current == null || (!current.hasPlayer(this.minecraft.player)
                && !PermissionBridge.has(this.minecraft.player, PermissionBridge.Node.ADMIN))) {
            this.minecraft.setScreen(new AllTeamsScreen());
        } else if (current != this.team) {
            this.team = current;
            this.waitingTicks = 0;
            this.rebuildWidgets();
        } else if (this.waitingTicks > 0 && --this.waitingTicks == 0) {
            this.rebuildWidgets();
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    private String playerName(UUID id) {
        if (id == null) return "—";
        var profile = this.minecraft.player.connection.getPlayerInfo(id);
        if (profile != null) return profile.getProfile().getName();
        String name = GameProfileCache.getName(id);
        return name.isBlank() ? id.toString() : name;
    }

    @Override
    public void renderBackground(@Nonnull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        this.center(g, TextHelper.shorten(this.font, this.team.getName(), 266), 10);
        switch (this.tab) {
            case TERRITORY -> this.renderTerritory(g);
            case SETTINGS -> {
                List<String> keys = RULES.get(this.section);
                for (int i = 0; i < keys.size(); i++) {
                    g.drawString(this.font, label(keys.get(i)), this.x(12), this.y(74 + i * 19), TEXT_COLOR, false);
                }
            }
            case ACCESS -> {
                if (this.section == 2) this.center(g, label("transfer_hint").getString(), 75);
                if (this.entries.isEmpty()) this.center(g, label("empty").getString(), 122);
                for (int i = 0; i < PAGE_SIZE && this.page * PAGE_SIZE + i < this.entries.size(); i++) {
                    String name = this.playerName(this.entries.get(this.page * PAGE_SIZE + i));
                    g.drawString(this.font, TextHelper.shorten(this.font, name, 180), this.x(12), this.y(99 + i * 19), TEXT_COLOR, false);
                }
                if (this.pageCount > 1) this.center(g, (this.page + 1) + " / " + this.pageCount, 183);
            }
        }
    }

    private void center(GuiGraphics g, String text, int y) {
        g.drawString(this.font, text, this.centeredX(this.font.width(text)), this.y(y), TEXT_COLOR, false);
    }

    private void renderTerritory(GuiGraphics g) {
        IslandPolicy policy = this.team.policy();
        BlockPos center = this.team.getIsland().getCenter();
        int r = policy.radius();
        this.row(g, 0, "owner", this.playerName(policy.owner()));
        this.row(g, 1, "center", center.getX() + ", " + center.getZ());
        this.row(g, 2, "radius", r < 0 ? label("unlimited").getString() : Integer.toString(r));
        if (r > 0) {
            long side = 2L * r;
            this.row(g, 3, "dimensions", side + " × " + side);
            this.row(g, 4, "area", String.format(Locale.ROOT, "%,d", side * side).replace(',', ' '));
            this.row(g, 5, "range_x", (center.getX() - r) + " … " + (center.getX() + r - 1));
            this.row(g, 6, "range_z", (center.getZ() - r) + " … " + (center.getZ() + r - 1));
        }
        this.row(g, 7, "purchased", policy.purchasedRadius() > 0 ? Integer.toString(policy.purchasedRadius()) : "—");
        if (policy.graceUntil() > System.currentTimeMillis()) {
            this.row(g, 8, "grace", ClientConfig.date.format(new Date(policy.graceUntil())));
        }
    }

    private void row(GuiGraphics g, int index, String key, String value) {
        int y = this.y(49 + index * 14);
        g.drawString(this.font, label(key), this.x(12), y, TEXT_COLOR, false);
        String shown = TextHelper.shorten(this.font, value, 150);
        g.drawString(this.font, shown, this.x(280 - this.font.width(shown)), y, 0x185745, false);
    }
}
