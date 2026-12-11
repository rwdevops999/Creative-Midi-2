package util.keyboards.yamaha.entity;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Contains keyboard internal information
 * - a list of available drives
 */

public class Keyboard {
    @Getter
    private final List<KbDrive> drives;

    public Keyboard() {
        drives = new ArrayList<>();
    }
}
