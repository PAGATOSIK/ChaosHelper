package com.chaoshelper.all.utils.other;

import com.chaoshelper.Client;

public final class LogUtility {
    private LogUtility() {}

    public static void debug(String message) {
        if (Client.IS_DEBUG) {
            Client.LOGGER.info("[debug] {}", message);
        }
    }

    public static void error(Object o, String where) {
        Client.LOGGER.error("[{}] {}", where, o);
    }
}
