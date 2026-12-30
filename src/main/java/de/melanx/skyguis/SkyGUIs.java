package de.melanx.skyguis;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.melanx.skyguis.client.ui.Theme;
import de.melanx.skyguis.network.EasyNetwork;
import de.melanx.skyguis.network.handler.OpenGui;
import de.melanx.skyguis.permissions.PermissionBridge;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.moddingx.libx.mod.ModXRegistration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(SkyGUIs.MODID)
public final class SkyGUIs extends ModXRegistration {

    private static SkyGUIs instance;
    private final EasyNetwork network;
    public final Logger logger;
    public static final String MODID = "spark108_skyblockgui";

    public SkyGUIs(IEventBus modBus, Dist dist, ModContainer container) {
        instance = this;
        this.network = new EasyNetwork(this);
        this.logger = LoggerFactory.getLogger(this.modid);

        if (dist.isClient()) {
            Theme.register(container);
            NeoForge.EVENT_BUS.register(new ClientEventHandler(modBus));
        }

        NeoForge.EVENT_BUS.addListener(SkyGUIs::registerClientCommands);
    }

    public static SkyGUIs getInstance() {
        return instance;
    }

    public static EasyNetwork getNetwork() {
        return instance.network;
    }

    @Override
    protected void setup(FMLCommonSetupEvent event) {
        // NO-OP
    }

    @Override
    protected void clientSetup(FMLClientSetupEvent event) {
        // NO-OP
    }

    public static void registerClientCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> guiCommand = Commands.literal("gui").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            if (!PermissionBridge.has(player, PermissionBridge.Node.OPEN)) {
                context.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("screen.spark108_skyblockgui.text.missing_permissions"));
                return 0;
            }
            SkyGUIs.getNetwork().openFor(player);
            return 1;
        });

        CommandDispatcher<CommandSourceStack> commandDispatcher = event.getDispatcher();

        commandDispatcher.register(Commands.literal("skyblock").then(guiCommand));
        commandDispatcher.register(Commands.literal("sky").then(guiCommand));
    }
}
