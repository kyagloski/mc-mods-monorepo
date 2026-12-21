package com.chaos.stocklinkcrafting.net;

import com.chaos.stocklinkcrafting.LinkedTable;
import com.chaos.stocklinkcrafting.StockLinkCrafting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** Client to server: fill this crafting menu's grid; one list of acceptable stacks per grid slot. */
public record TransferPayload(int containerId, boolean max, List<List<ItemStack>> grid) implements CustomPacketPayload {
    public static final Type<TransferPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StockLinkCrafting.ID, "transfer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransferPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TransferPayload::containerId,
            ByteBufCodecs.BOOL, TransferPayload::max,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC.apply(ByteBufCodecs.list(9)), TransferPayload::grid,
            TransferPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TransferPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) LinkedTable.transfer(p, msg);
        });
    }
}
