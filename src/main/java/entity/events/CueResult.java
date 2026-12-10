package entity.events;

public record CueResult(
        ChordMbtPosition position,
        String cueText,
        byte[] metaPayload,
        String hexString
) {}
