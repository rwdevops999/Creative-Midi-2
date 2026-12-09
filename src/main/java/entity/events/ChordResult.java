package entity.events;

public record ChordResult(ChordMbtPosition position, byte[] metaEventBytes, String chordName, String hexString) {}
