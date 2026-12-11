package entity.midi;

/**
 * The MBT Values
 */
public record MbtPosition(long measure, long beat, long tickWithinBeat) {

    @Override
    public String toString() {
        return String.format("%03d:%1d:%04d",
                this.measure,
                this.beat,
                this.tickWithinBeat);
    }
}
