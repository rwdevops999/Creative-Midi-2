package entity.events;

public record NoteEventResult(
        EventMbtPosition position,
        int channel,
        int note,
        int velocity,
        String hex
) {
}