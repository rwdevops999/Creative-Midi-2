package entity.events;

public record EventMbtPosition(int measure, int beat, int tick) {
    public static EventMbtPosition parse(String mbtString) {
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
            return new EventMbtPosition(measure, beat, tick);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Non-numeric value in MBT string: " + mbtString, e);
        }
    }

    @Override
    public String toString() {
        return String.format("%03d:%d:%04d", measure, beat, tick);
    }
}
