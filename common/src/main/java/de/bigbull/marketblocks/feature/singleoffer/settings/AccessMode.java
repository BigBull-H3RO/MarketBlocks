package de.bigbull.marketblocks.feature.singleoffer.settings;

/**
 * Defines whether the shop access list acts as a whitelist or blacklist.
 */
public enum AccessMode {
    WHITELIST,
    BLACKLIST;

    private static final AccessMode[] VALUES = values();

    public AccessMode next() {
        return VALUES[(this.ordinal() + 1) % VALUES.length];
    }
}
