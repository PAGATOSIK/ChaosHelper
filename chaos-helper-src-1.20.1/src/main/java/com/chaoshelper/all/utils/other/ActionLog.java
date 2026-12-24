package com.chaoshelper.all.utils.other;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Session log of BanFriend bans and ChatChecker mutes for the Action Log GUI.
 */
public final class ActionLog {
    public static final int MAX_ENTRIES = 40;

    public static final class BanEntry {
        public final String requester;
        public final String target;
        public final String duration;
        public final long timeMs;

        public BanEntry(String requester, String target, String duration) {
            this.requester = requester;
            this.target = target;
            this.duration = duration;
            this.timeMs = System.currentTimeMillis();
        }
    }

    public static final class MuteEntry {
        public final String player;
        public final String text;
        public final String reason; // rule id e.g. 1.1
        public final String category; // family/insult/spam
        public final long timeMs;

        public MuteEntry(String player, String text, String reason, String category) {
            this.player = player;
            this.text = text == null ? "" : text;
            this.reason = reason;
            this.category = category;
            this.timeMs = System.currentTimeMillis();
        }
    }

    private static final List<BanEntry> bans = new ArrayList<>();
    private static final List<MuteEntry> mutes = new ArrayList<>();

    private ActionLog() {}

    public static synchronized void addBan(String requester, String target, String duration) {
        bans.add(0, new BanEntry(requester, target, duration));
        while (bans.size() > MAX_ENTRIES) bans.remove(bans.size() - 1);
    }

    public static synchronized void addMute(String player, String text, String reason, String category) {
        mutes.add(0, new MuteEntry(player, text, reason, category));
        while (mutes.size() > MAX_ENTRIES) mutes.remove(mutes.size() - 1);
    }

    public static synchronized void removeBan(BanEntry e) {
        bans.remove(e);
    }

    public static synchronized void removeMute(MuteEntry e) {
        mutes.remove(e);
    }

    /** Откат последнего мута по нику (если сервер отклонил /mute). */
    public static synchronized boolean removeLatestMute(String player) {
        if (player == null) return false;
        for (int i = 0; i < mutes.size(); i++) {
            MuteEntry e = mutes.get(i);
            if (e.player != null && e.player.equalsIgnoreCase(player)) {
                mutes.remove(i);
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean removeLatestBan(String target) {
        if (target == null) return false;
        for (int i = 0; i < bans.size(); i++) {
            BanEntry e = bans.get(i);
            if (e.target != null && e.target.equalsIgnoreCase(target)) {
                bans.remove(i);
                return true;
            }
        }
        return false;
    }

    public static synchronized void clear() {
        bans.clear();
        mutes.clear();
    }

    public static synchronized List<BanEntry> getBans() {
        return Collections.unmodifiableList(new ArrayList<>(bans));
    }

    public static synchronized List<MuteEntry> getMutes() {
        return Collections.unmodifiableList(new ArrayList<>(mutes));
    }
}
