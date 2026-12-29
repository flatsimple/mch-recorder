package ir.mc1h.bamboo;

/**
 * Server-side names and recipe sizes. Measured on 2026-12-29 on mc.gameup.ir
 * (SkyMine Beta 0.1.8-CE, client 1.21.11) from a recorder report and screenshots.
 */
final class SkyMineExchange {
    static final String COMMAND = "tabdil";
    static final String MAIN_TITLE = "Exchange | Main Menu";
    static final String COMPRESSOR_TITLE = "Exchange | Compresser";
    static final String COMPRESS_BUTTON_NAME = "Compress";

    static final String DATA_ROOT = "PublicBukkitValues";
    static final String ITEM_ID_KEY = "gconverts:item-id";
    static final String COMPRESSED_ID = "compressed_block_of_stripped_bamboo";
    static final String ESSENCE_ID = "super_compressed_block_of_stripped_bamboo";

    static final int RAW_PER_COMPRESSED = 36;
    static final int COMPRESSED_PER_ESSENCE = 24;

    private SkyMineExchange() {
    }
}
