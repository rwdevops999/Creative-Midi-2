package entity.events;

public record EventResult(EventMbtPosition position, byte[] eventBytes, String eventName, String hexString) {}
