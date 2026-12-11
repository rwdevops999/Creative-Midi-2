package entity.playlist;

import entity.sysex.Sysex;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

public class SongControl {
    @Getter
    private final String songName;

    @Getter
    @Setter
    private List<Sysex> preMappings = new ArrayList<>();

    @Getter
    @Setter
    private List<Sysex> postMappings = new ArrayList<>();

    public SongControl() {
        this.songName = "";
    }

    public SongControl(String name) {
        this.songName = name;
    }
}
