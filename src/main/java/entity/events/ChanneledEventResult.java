package entity.events;

public record ChanneledEventResult(EventMbtPosition position, int channel, int value, String hexString) {}

