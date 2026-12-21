package com.chaos.stocklinkcrafting.net;

import com.chaos.stocklinkcrafting.StockLinkCrafting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Server to client: this crafting menu is Stock-Linked, and this is what the nearby vaults hold. The client knows its own inventory but not these, and JEI needs them to show what's missing.
 */
public record StockPayload(int containerId, int vaults, int radius, List<ItemStack> items, List<Integer> counts) implements CustomPacketPayload {
    public static final Type<StockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StockLinkCrafting.ID, "stock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StockPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StockPayload::containerId,
            ByteBufCodecs.VAR_INT, StockPayload::vaults,
            ByteBufCodecs.VAR_INT, StockPayload::radius,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, StockPayload::items,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StockPayload::counts,
            StockPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StockPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientStock.set(msg));
    }
}
