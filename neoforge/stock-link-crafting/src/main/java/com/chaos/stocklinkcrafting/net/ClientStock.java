package com.chaos.stocklinkcrafting.net;

/** What the server last said about the open crafting menu. Plain data: safe to load on either side. */
public final class ClientStock {
    private static volatile StockPayload current;

    private ClientStock() {
    }

    static void set(StockPayload p) {
        current = p;
    }

    /** The stock for this menu, or null if it isn't a Stock-Linked table (or the server lacks this mod). */
    public static StockPayload forMenu(int containerId) {
        StockPayload p = current;
        return p != null && p.containerId() == containerId ? p : null;
    }
}
