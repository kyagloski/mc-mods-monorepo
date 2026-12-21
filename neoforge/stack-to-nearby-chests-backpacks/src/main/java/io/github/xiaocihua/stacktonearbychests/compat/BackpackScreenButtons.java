package io.github.xiaocihua.stacktonearbychests.compat;

import io.github.xiaocihua.stacktonearbychests.InventoryActions;
import io.github.xiaocihua.stacktonearbychests.ModOptions;
import io.github.xiaocihua.stacktonearbychests.StackToNearbyChestsClient;
import io.github.xiaocihua.stacktonearbychests.gui.PosUpdatableButtonWidget;
import io.github.xiaocihua.stacktonearbychests.mixin.HandledScreenAccessor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;

/**
 * Patch: "Stack to nearby containers" button on Sophisticated Backpacks screens.
 * The transfer runs on the server (see {@link NearbyTransfer}): matching items from the player inventory and
 * from the open backpack go straight into nearby containers and Create item vaults that already hold that item.
 * No other container windows are opened, so the backpack window stays open and keeps working (sorting etc.).
 * Works in singleplayer and on servers that have this patch; elsewhere it falls back to the normal quick stack.
 */
@EventBusSubscriber(modid = "stacktonearbychests", value = Dist.CLIENT)
public final class BackpackScreenButtons {
    private static boolean broken;
    private static Method buttonBuilder;
    private static Method tooltipWithHint;
    private static PosUpdatableButtonWidget ourButton;
    private BackpackScreenButtons() {}

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (broken || !(event.getScreen() instanceof BackpackScreen screen)) return;
        try {
            ModOptions.Appearance appearance = ModOptions.get().appearance;
            if (!appearance.showStackToNearbyContainersButton.booleanValue()) return;
            if (buttonBuilder == null) {
                buttonBuilder = StackToNearbyChestsClient.class.getDeclaredMethod("buttonBuilder",
                        AbstractContainerScreen.class, String.class, Component.class);
                buttonBuilder.setAccessible(true);
                tooltipWithHint = StackToNearbyChestsClient.class.getDeclaredMethod("getTooltipWithHint", String.class);
                tooltipWithHint.setAccessible(true);
            }
            Component tooltip = appearance.showButtonTooltip.booleanValue()
                    ? (Component) tooltipWithHint.invoke(null, "stack-to-nearby-chests.tooltip.stackToNearbyContainersButton")
                    : null;
            PosUpdatableButtonWidget.Builder builder = (PosUpdatableButtonWidget.Builder)
                    buttonBuilder.invoke(null, screen, "quick_stack_to_nearby_containers_button", tooltip);
            PosUpdatableButtonWidget button = builder
                    .setPosUpdater(BackpackScreenButtons::position)
                    .setPressAction(b -> onPress(screen))
                    .build();
            ourButton = button;
            StackToNearbyChestsClient.currentStackToNearbyContainersButton = Optional.of(button);
            event.addListener(button);
        } catch (Throwable t) {
            broken = true;
            System.err.println("[stacktonearbychests backpack patch] could not add button: " + t);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (ourButton != null && StackToNearbyChestsClient.currentStackToNearbyContainersButton
                .map(b -> b == ourButton).orElse(false)) {
            StackToNearbyChestsClient.currentStackToNearbyContainersButton = Optional.empty();
        }
        if (event.getScreen() instanceof BackpackScreen) ourButton = null;
    }

    // Offsets are relative to the vanilla 176x166 inventory; anchor them to the player-inventory
    // part at the bottom (centred) of the larger backpack window.
    private static PosUpdatableButtonWidget.Position position(HandledScreenAccessor s) {
        ModOptions.Appearance a = ModOptions.get().appearance;
        return new PosUpdatableButtonWidget.Position(
                s.getX() + (s.getBackgroundWidth() - 176) / 2 + a.stackToNearbyContainersButtonPosX.intValue(),
                s.getY() + s.getBackgroundHeight() - 166 + a.stackToNearbyContainersButtonPosY.intValue());
    }

    private static void onPress(BackpackScreen screen) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isShiftKeyDown()) return;
        if (!TransferClient.serverSupports()) {
            // Server without this patch: can't touch the backpack directly; close it first so the window
            // doesn't end up detached, then do the normal inventory quick stack.
            player.closeContainer();
            InventoryActions.stackToNearbyContainers();
            return;
        }
        // The server moves matching items from the player inventory and the open backpack straight into
        // nearby containers (the mod's stacking targets plus Create item vaults). The backpack stays open.
        ModOptions.Behavior behavior = ModOptions.get().behavior;
        PacketDistributor.sendToServer(new TransferPayload(TransferPayload.BACKPACK,
                TransferClient.stackableSlots(player, screen.getMenu(), null),
                List.copyOf(behavior.stackingTargets), List.copyOf(behavior.itemsThatWillNotBeStacked)));
    }
}
