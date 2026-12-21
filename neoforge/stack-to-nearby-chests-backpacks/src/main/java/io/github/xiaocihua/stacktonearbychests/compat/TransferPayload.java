package io.github.xiaocihua.stacktonearbychests.compat;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server request.
 * mode: STACK = player inventory into nearby item vaults; RESTOCK = top up player stacks from nearby vaults;
 * BACKPACK = player inventory and the open Sophisticated Backpack into nearby target containers and vaults.
 * slots: player inventory indices (0-35) the client allows to move (hotbar option, favourites already applied).
 * targets: block ids the client's options allow as stacking targets (BACKPACK mode only).
 * skip: item ids that must not be moved.
 */
public record TransferPayload(byte mode, List<Integer> slots, List<String> targets, List<String> skip)
        implements CustomPacketPayload {
    public static final byte STACK = 0, RESTOCK = 1, BACKPACK = 2;
    private static final int MAX_ENTRIES = 1024, MAX_ID = 256;

    public static final Type<TransferPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("stacktonearbychests", "nearby_transfer"));

    public static final StreamCodec<FriendlyByteBuf, TransferPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeByte(p.mode);
                buf.writeVarInt(p.slots.size());
                for (int s : p.slots) buf.writeVarInt(s);
                writeStrings(buf, p.targets);
                writeStrings(buf, p.skip);
            },
            buf -> {
                byte mode = buf.readByte();
                int n = size(buf);
                List<Integer> slots = new ArrayList<>(n);
                for (int i = 0; i < n; i++) slots.add(buf.readVarInt());
                return new TransferPayload(mode, slots, readStrings(buf), readStrings(buf));
            });

    private static int size(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > MAX_ENTRIES) throw new IllegalArgumentException("too many entries: " + n);
        return n;
    }

    private static void writeStrings(FriendlyByteBuf buf, List<String> list) {
        int n = Math.min(list.size(), MAX_ENTRIES);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) buf.writeUtf(list.get(i), MAX_ID);
    }

    private static List<String> readStrings(FriendlyByteBuf buf) {
        int n = size(buf);
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(buf.readUtf(MAX_ID));
        return out;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
