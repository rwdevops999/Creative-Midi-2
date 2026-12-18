package entity.events;

import entity.voice.Patch;

public record PatchEventResult(EventMbtPosition position, int channel, Patch patch, String hexStrings) {}

