package de.melanx.skyguis.client.screen.notification;

import de.melanx.skyguis.client.screen.BaseScreen;
import de.melanx.skyguis.client.screen.base.NotificationScreen;
import de.melanx.skyguis.client.ui.Ui;
import de.melanx.skyguis.util.ComponentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;

public class InformationScreen extends NotificationScreen {
    private InformationScreen(Component component) {
        super(List.of(component));
    }

    public static void open(Component component) {
        Minecraft.getInstance().pushGuiLayer(new InformationScreen(component));
    }

    @Override
    protected void initContent() {
        this.addRenderableWidget(Ui.button(this.centeredX(100), this.y(this.ySize - 30), 100, 20,
                ComponentBuilder.button("ok"), this::onClose));
    }
}
