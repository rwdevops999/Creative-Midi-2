package entity.events;

import javax.swing.text.Position;

public record ChordMbtPosition(int measure, int beat, int tick) {
    public static ChordMbtPosition parse(String mbtString) {
        if (mbtString == null || mbtString.isBlank()) {
            throw new IllegalArgumentException("MBT string cannot be null or empty");
        }

        String[] parts = mbtString.trim().split(":");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid MBT format (expected M:B:T): " + mbtString);
        }

        try {
            int measure = Integer.parseInt(parts[0].trim());
            int beat    = Integer.parseInt(parts[1].trim());
            int tick    = Integer.parseInt(parts[2].trim());
            return new ChordMbtPosition(measure, beat, tick);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Non-numeric value in MBT string: " + mbtString, e);
        }
    }

    @Override
    public String toString() {
        return String.format("%d:%d:%03d", measure, beat, tick);
    }
}
