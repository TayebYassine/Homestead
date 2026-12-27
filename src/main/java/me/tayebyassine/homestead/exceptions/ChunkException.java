package me.tayebyassine.homestead.exceptions;

import org.jetbrains.annotations.NotNull;

/**
 * Thrown when a chunk operation cannot be done.
 */
public final class ChunkException extends RuntimeException {

    /**
     * Reasons why a chunk operation can fail.
     */
    public enum Reason {
        LAND_NOT_FOUND,
        CHUNK_NOT_FOUND,
        CHUNK_IN_DISABLED_WORLD,
        CHUNK_NOT_ADJACENT_TO_LAND,
        CHUNK_WOULD_SPLIT_LAND,
        CHUNK_ALREADY_CLAIMED;

        /**
         * Returns the sentence of the language file for a claim that ended with this reason.
         *
         * @param single Whether one chunk was to be claimed.
         * @return Sentence of the language file for a claim that ended with this reason.
         */
        public String getClaimMessage(boolean single) {
            return switch (this) {
                case CHUNK_IN_DISABLED_WORLD -> single ? "commands.claim.single_chunk_world_disabled" : "commands.claim.world_disabled";
                case CHUNK_ALREADY_CLAIMED -> single ? "commands.claim.single_chunk_already_claimed" : "commands.claim.chunks_already_claimed";
                case CHUNK_NOT_ADJACENT_TO_LAND -> "commands.claim.chunk_not_adjacent";
                default -> "commands.claim.chunk_claim_failed";
            };
        }
    }

    private final Reason reason;

    /**
     * Creates a new chunk exception.
     *
     * @param reason Reason for the action.
     */
    public ChunkException(@NotNull Reason reason) {
        super("Chunk operation failed: " + reason);

        this.reason = reason;
    }

    /**
     * Returns the reason of the failure.
     *
     * @return Reason of the failure.
     */
    public Reason getReason() {
        return reason;
    }

    /**
     * Returns the sentence of the language file for the claim that ended with this exception.
     *
     * @param single Whether one chunk was to be claimed.
     * @return Sentence of the language file for the claim that ended with this exception.
     */
    public String getClaimMessage(boolean single) {
        return reason.getClaimMessage(single);
    }
}
