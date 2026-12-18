package entity.voice;

import entity.NameEntity;
import javafx.beans.property.*;
import lombok.Getter;
import lombok.Setter;

import java.io.*;
import java.util.Objects;

public class Patch extends NameEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L; //

    @Getter
    private String type;

    @Getter
    @Setter
    private Integer msb;

    @Getter
    @Setter
    private Integer lsb;

    @Setter
    @Getter
    private transient Integer bank;

    @Getter
    @Setter
    private Integer pc;

    @Getter
    private Group parent;

    @Getter
    @Setter
    private Patch linkedPatch;

    @Getter
    private String path;

    public Patch() {
        linkedPatch = null;
    }

    public Patch(Group group, String type, String name, String path, String msb, String lsb, String pc) {
        this();

        this.name = name;
        this.path = path;
        this.type = type;
        this.parent = group;
        this.msb = Integer.parseInt(msb);
        this.lsb = Integer.parseInt(lsb);
        this.pc = Integer.parseInt(pc);
        this.bank = (this.msb << 7) | this.lsb;
    }

    public Patch(Patch patch) {
        this();

        this.name = patch.name;
        this.path = patch.path;
        this.type = patch.type;
        this.msb = patch.msb;
        this.lsb = patch.lsb;
        this.pc = patch.pc;
        this.bank = patch.bank;
    }

    public Patch(String msb, String lsb, String pc) {
        this();

        this.msb = Integer.parseInt(msb);
        this.lsb = Integer.parseInt(lsb);
        this.pc = Integer.parseInt(pc);
    }

    public Patch(Integer msb, Integer lsb, Integer pc) {
        this();

        this.msb = msb;
        this.lsb = lsb;
        this.pc = pc;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }

        if (!(obj instanceof Patch other)) {
            return false;
        }

        return Objects.equals(this.msb, other.msb) && Objects.equals(this.lsb, other.lsb) && Objects.equals(this.pc, other.pc);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.msb, this.lsb, this.pc);
    }

    public String getName() {
        return this.name;
    }

    public void setName(String patch) {
        this.name = patch;
    }

    @Override
    public String toString() {

        return name +
                "[" +
                "BANK=" + bank +
                ", MSB=" + msb +
                ", LSB=" + lsb +
                ", PC=" + pc +
                "]";
    }

    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        // 1. Write the non-transient fields (such as if applicable)
        out.defaultWriteObject();

        // 2. Write the objects and de raw values of the transient properties
        out.writeObject(parent);               // write Group object
        out.writeObject(name);          // write String object
        out.writeInt(msb);               // write primitieve int (more efficient)
        out.writeInt(lsb);               // write primitieve int
        out.writeInt(Objects.requireNonNullElse(pc, -1));
        out.writeObject(path);
    }

    // Called by ObjectInputStream (behind the scenes)
    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        // 1. Read the non-transient fields
        in.defaultReadObject();

        // 2. Read exactly the same sequence te fields back!
        this.parent = (Group) in.readObject();  // Cast terug naar Group

        this.name = (String) in.readObject();

        int rawMsb = in.readInt();
        this.msb = rawMsb;

        int rawLsb = in.readInt();
        this.lsb = rawLsb;

        int rawPc = in.readInt();
        if (rawPc == -1) {
            this.pc = null;
        } else {
            this.pc = rawPc;
        }

        this.path = (String) in.readObject();

        // 3. Don't forget to recalculate the bank property and to initialize!
        this.bank = (rawMsb << 7) | rawLsb;
    }
}