package com.polyo.polyo.matchroom.service;

/** Room changes that connected game sockets must hear about. Published inside the changing transaction. */
public final class MatchRoomEvents {
    private MatchRoomEvents() {
    }

    /**
     * The room was deleted while no game was running: by the host's delete, the host leaving, or nobody
     * being connected to it for a while.
     */
    public record Closed(long roomId) {
    }

    /** A guest left the room while no game was running. */
    public record MemberLeft(long roomId, String userId) {
    }
}
