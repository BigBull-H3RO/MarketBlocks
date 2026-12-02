package de.bigbull.marketblocks.core.config.toml;

/**
 * Defines whether a configuration is local to clients or synchronized from the server.
 */
public enum TomlConfigType {
    /**
     * Local client preferences that are never sent to or overridden by a server.
     */
    CLIENT,

    /**
     * Server-authoritative rules synchronized to clients in memory while connected.
     */
    SERVER
}
