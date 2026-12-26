package de.melanx.skyguis.network.handler;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.events.SkyblockHooks;
import de.melanx.skyblockbuilder.util.SkyComponents;
import de.melanx.skyguis.SkyGUIs;
import de.melanx.skyguis.network.EasyNetwork;
import de.melanx.skyguis.permissions.PermissionBridge;
import de.melanx.skyguis.util.ComponentBuilder;
import de.melanx.skyguis.util.LoadingResult;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.HandlerThread;
import org.moddingx.libx.network.PacketHandler;
import ru.spark108.fixes.skyblock.SafeIslandDeletion;

import javax.annotation.Nonnull;
import java.util.UUID;

public class DeleteTeam extends PacketHandler<DeleteTeam.Message> {

    public static final CustomPacketPayload.Type<Message> TYPE = new CustomPacketPayload.Type<>(SkyGUIs.getInstance().resource("delete_team"));

    public DeleteTeam() {
        super(TYPE, PacketFlow.SERVERBOUND, Message.CODEC, HandlerThread.MAIN);
    }

    @Override
    public void handle(Message msg, IPayloadContext ctx) {
        ServerPlayer player = (ServerPlayer) ctx.player();
        EasyNetwork network = SkyGUIs.getNetwork();
        SkyblockSavedData data = SkyblockSavedData.get(player.level());
        Team team = data.getTeam(msg.team());

        if (team == null || team.isSpawn()) {
            network.handleLoadingResult(ctx, LoadingResult.Status.FAIL, SkyComponents.ERROR_TEAM_NOT_EXIST);
            return;
        }
        if (!PermissionBridge.canManage(player, team, PermissionBridge.Node.DELETE)) {
            network.handleLoadingResult(ctx, LoadingResult.Status.FAIL, ComponentBuilder.text("missing_permissions"));
            return;
        }
        if (SkyblockHooks.onManageDeleteTeam(player.createCommandSourceStack(), team)) {
            network.handleLoadingResult(ctx, LoadingResult.Status.FAIL, SkyComponents.DENIED_DELETE_TEAM);
            return;
        }

        SafeIslandDeletion.ScheduleResult result = SafeIslandDeletion.schedule(player, team);
        switch (result) {
            case SCHEDULED -> network.handleLoadingResult(ctx, LoadingResult.Status.SUCCESS, ComponentBuilder.text("delete_scheduled"));
            case ALREADY_PENDING -> network.handleLoadingResult(ctx, LoadingResult.Status.FAIL, ComponentBuilder.text("delete_pending"));
            case INVALID -> network.handleLoadingResult(ctx, LoadingResult.Status.FAIL, SkyComponents.ERROR_TEAM_NOT_EXIST);
        }
    }

    public record Message(UUID team) implements CustomPacketPayload {

        public static final StreamCodec<RegistryFriendlyByteBuf, Message> CODEC = StreamCodec.of(
                (buffer, msg) -> buffer.writeUUID(msg.team()),
                buffer -> new Message(buffer.readUUID())
        );

        @Nonnull
        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
