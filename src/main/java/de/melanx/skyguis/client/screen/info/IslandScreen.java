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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import ru.spark108.skyblock.client.GameProfileCache;
import ru.spark108.skyblock.data.SkyblockSavedData;
import ru.spark108.skyblock.data.Team;
import ru.spark108.skyblock.protection.IslandAccess;
import ru.spark108.skyblock.protection.IslandPolicy;
import ru.spark108.skyblock.world.IslandWorldSettings;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.Color;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Only the server changes island policy. The client always displays the last synchronized snapshot. */
final class IslandScreen extends BaseScreen {

    enum Tab {
        TERRITORY(77), SETTINGS(72), WORLD(53), ACCESS(58);

        private final int width;

        Tab(int width) {
            this.width = width;
        }

        Component label() {
            return IslandScreen.label(this.name().toLowerCase(Locale.ROOT));
        }
    }

    private static final List<List<String>> RULES = List.of(
            List.of("pvp", "explosions", "mob_griefing", "fire_spread", "hostile_spawns", "peaceful_spawns", "member_invites"),
            List.of("guest_doors", "guest_controls", "guest_pickup", "guest_drop", "guest_flight"),
            List.of("trusted_build", "trusted_containers", "trusted_machines", "trusted_entities", "trusted_buckets", "trusted_pickup", "trusted_drop")
    );
    private static final List<String> SECTIONS = List.of("island", "guests", "trusted");
    private static final List<String> LISTS = List.of("trusted", "banned", "transfer");
    private static final List<String> WORLD_SECTIONS = List.of("climate", "biome");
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
    @Nullable private ResourceLocation worldDimension;
    @Nullable private BiomePicker biomePicker;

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
        this.worldDimension = this.islandDimension();
        this.biomePicker = null;
        int left = 10;
        for (Tab target : Tab.values()) {
            Button button = this.button(left, 25, target.width, target.label(), () -> {
                this.tab = target;
                this.selectSection(0);
            });
            left += target.width + 4;
            button.active = this.tab != target && (target != Tab.ACCESS || this.canEdit());
            if (target == Tab.ACCESS && !this.canEdit()) button.setTooltip(Tooltip.create(label("owner_only")));
        }
        List<String> sections = switch (this.tab) {
            case TERRITORY -> List.of();
            case SETTINGS -> SECTIONS;
            case WORLD -> this.worldDimension == null ? List.of() : WORLD_SECTIONS;
            case ACCESS -> LISTS;
        };
        for (int i = 0; i < sections.size(); i++) {
            int target = i;
            int spacing = 276 / sections.size();
            this.button(10 + spacing * i, 47, spacing - 4, label(sections.get(i)),
                    () -> this.selectSection(target)).active = this.section != i;
        }
        if (this.tab == Tab.TERRITORY) {
            boolean ownIsland = this.team.hasPlayer(this.minecraft.player);
            this.button(10, 178, 134, label("show"), () -> this.showInGame("protection show"))
                    .active = ownIsland && this.team.policy().radius() > 0;
            this.button(148, 178, 134, label("limits"), () -> this.showInGame("limits")).active = ownIsland;
        }
        if (this.tab == Tab.SETTINGS) this.addSettings();
        if (this.tab == Tab.WORLD && this.worldDimension != null) {
            IslandWorldSettings settings = this.team.worldSettings(this.worldDimension);
            if (this.section == 0) this.addClimate(settings);
            else this.addBiomes(settings);
        }
        if (this.tab == Tab.ACCESS) {
            this.addAccessControls();
            this.button(10, 204, 154, label("eject"), () -> this.confirm(label("confirm_eject"), "eject", "")).active = this.waitingTicks == 0;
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
                    () -> this.send("toggle", key, !value));
            button.active = this.canEdit() && this.waitingTicks == 0;
            button.setTooltip(Tooltip.create(this.canEdit() ? label(key) : label("owner_only")));
        }
    }

    @Nullable
    private ResourceLocation islandDimension() {
        if (this.minecraft.level == null) return null;
        ResourceLocation id = this.minecraft.level.dimension().location();
        return this.team.getId().equals(IslandAccess.islandId(id)) ? id : null;
    }

    private void sendWorld(String action, String value) {
        if (!this.canEdit() || this.waitingTicks != 0 || this.worldDimension == null
                || !this.worldDimension.equals(this.islandDimension())) return;
        if (this.biomePicker != null) this.page = this.biomePicker.page();
        if (action.equals("time") || action.equals("reset")) this.input = "";
        this.waitingTicks = 60;
        SkyGUIs.getNetwork().changeIslandWorld(this.team.getId(), this.worldDimension, action, value);
        this.rebuildWidgets();
    }

    private void addClimate(IslandWorldSettings settings) {
        boolean edit = this.canEdit() && this.waitingTicks == 0;
        var type = this.minecraft.level.dimensionType();
        if (!type.hasFixedTime()) {
            List<String> presets = List.of("day", "noon", "night", "midnight");
            int[] ticks = {1000, 6000, 13000, 18000};
            for (int i = 0; i < presets.size(); i++) {
                String preset = presets.get(i);
                this.button(10 + 69 * i, 83, 65, label(preset), () -> this.sendWorld("time", preset))
                        .active = edit && settings.time() != ticks[i];
            }
            var time = new EditBox(this.font, this.x(11), this.y(106), 131, 16, label("ticks"));
            time.setMaxLength(5);
            time.setFilter(s -> s.matches("[0-9]{0,5}"));
            time.setHint(label("ticks"));
            time.setEditable(edit);
            Button apply = this.button(148, 105, 65, label("apply"), () -> this.sendWorld("time", time.getValue()));
            time.setResponder(value -> {
                this.input = value;
                int tick = value.isEmpty() ? -1 : Integer.parseInt(value);
                apply.active = edit && tick >= 0 && tick < 24000 && tick != settings.time();
            });
            time.setValue(this.input);
            this.addRenderableWidget(time);
            this.button(217, 105, 65, label("reset"), () -> this.sendWorld("time", "reset"))
                    .active = edit && settings.time() >= 0;
        }
        if (type.hasSkyLight() && !type.hasCeiling()) {
            List<String> options = List.of("clear", "rain", "thunder", "reset");
            for (int i = 0; i < options.size(); i++) {
                String weather = options.get(i);
                this.button(10 + 69 * i, 141, 65, label(weather), () -> this.sendWorld("weather", weather))
                        .active = edit && !settings.weather().equals(weather);
            }
        }
        ResourceLocation dimension = this.minecraft.level.dimension().location();
        this.button(10, 178, 272, label("reset_world"), () -> this.minecraft.setScreen(new ConfirmScreen(approved -> {
            this.minecraft.setScreen(this);
            if (approved && dimension.equals(this.worldDimension)) this.sendWorld("reset", "");
        }, label("reset_world_confirm"), label("reset_world_info"))))
                .active = edit && !IslandWorldSettings.DEFAULT.equals(settings);
    }

    private void addBiomes(IslandWorldSettings settings) {
        boolean edit = this.canEdit() && this.waitingTicks == 0;
        this.button(200, 83, 82, label("reset"), () -> this.sendWorld("biome", "reset"))
                .active = edit && settings.biome() != null;
        this.biomePicker = new BiomePicker(this.font, this.x(10), this.y(104),
                this.minecraft.level.registryAccess().registryOrThrow(Registries.BIOME).keySet(), settings.biome(),
                edit, id -> this.sendWorld("biome", id.toString()), this::addRenderableWidget);
        var search = new EditBox(this.font, this.x(11), this.y(84), 183, 16, label("find_biome"));
        search.setMaxLength(256);
        search.setHint(label("find_biome"));
        search.setValue(this.input);
        this.biomePicker.filter(this.input, this.page);
        search.setResponder(value -> {
            this.input = value;
            this.biomePicker.filter(value, 0);
        });
        this.addRenderableWidget(search);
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
            String action = this.section == 0 ? "trust" : "ban";
            Button add = this.button(195, 70, 87, label(action), () -> this.send(action, name.getValue().trim(), false));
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
                if (this.section == 2) this.confirm(label("confirm_transfer", this.playerName(id)), action, id.toString());
                else this.send(action, id.toString(), false);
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

    private void confirm(Component question, String action, String argument) {
        this.minecraft.setScreen(new ConfirmScreen(approved -> {
            this.minecraft.setScreen(this);
            if (approved) this.send(action, argument, false);
        }, question, label("confirm_notice")));
    }

    private void showInGame(String command) {
        var player = this.minecraft.player;
        if (player == null || !this.team.hasPlayer(player)) return;
        this.minecraft.setScreen(null);
        player.connection.sendCommand("skyblock " + command);
    }

    private void send(String action, String argument, boolean enabled) {
        if (this.waitingTicks != 0 || !this.canEdit()) return;
        this.waitingTicks = 60;
        this.input = "";
        SkyGUIs.getNetwork().changeIslandProtection(this.team.getId(), action, argument, enabled);
        this.rebuildWidgets();
    }

    @Override
    public void tick() {
        if (this.minecraft.level == null || this.minecraft.player == null) return;
        Team current = SkyblockSavedData.get(this.minecraft.level).getTeam(this.team.getId());
        if (current == null || (!current.hasPlayer(this.minecraft.player)
                && !PermissionBridge.has(this.minecraft.player, PermissionBridge.Node.ADMIN))) {
            this.minecraft.setScreen(new AllTeamsScreen());
        } else if (current != this.team || !Objects.equals(this.worldDimension, this.islandDimension())) {
            if (this.biomePicker != null) this.page = this.biomePicker.page();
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
            case WORLD -> this.renderWorld(g);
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

    private void renderWorld(GuiGraphics g) {
        if (this.worldDimension == null) {
            this.center(g, label("visit_world").getString(), 115);
            return;
        }
        IslandWorldSettings settings = this.team.worldSettings(this.worldDimension);
        if (this.section == 1) {
            String current = settings.biome() == null ? label("natural").getString() : BiomePicker.nameOf(settings.biome());
            this.center(g, TextHelper.shorten(this.font, label("active_biome", current).getString(), 266), 71);
            if (this.biomePicker != null) this.center(g, this.biomePicker.pageText(), 187);
            return;
        }
        var type = this.minecraft.level.dimensionType();
        int time = settings.time();
        String clock = time < 0 ? label("natural").getString() : String.format(Locale.ROOT, "%02d:%02d (%d)",
                (time / 1000 + 6) % 24, (time % 1000) * 60 / 1000, time);
        this.center(g, (type.hasFixedTime() ? label("fixed_time") : label("time", clock)).getString(), 71);
        String weather = settings.weather().equals("reset") ? "natural" : settings.weather();
        this.center(g, (type.hasSkyLight() && !type.hasCeiling()
                ? label("weather", label(weather)) : label("no_weather")).getString(), 129);
        if (!this.canEdit()) this.center(g, label("world_viewer").getString(), 165);
        else if (this.waitingTicks != 0) this.center(g, label("saving").getString(), 165);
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
