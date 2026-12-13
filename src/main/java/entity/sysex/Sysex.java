package entity.sysex;

import com.fasterxml.jackson.annotation.JsonIgnore;
import entity.NameEntity;
import lombok.Getter;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public class Sysex extends NameEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Getter
    private SysexContent content;

    public Sysex() {
        super();
        this.content = new SysexContent();
    }

    public Sysex(String name) {
        this();

        this.name = name;
    }

    public Sysex(Sysex other) {
        this();

        this.name = other.name;
        this.content = new SysexContent(other.content);
    }

    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }

        if (!(obj instanceof Sysex other)) {
            return false;
        }

        return Objects.equals(this.name, other.name) &&
               Objects.equals(this.content, other.content);    }

    @Override
    public int hashCode() {
        return Objects.hash(name, content);
    }

    @JsonIgnore
    public boolean isEmpty() {
        return (name == null || name.isEmpty()) &&
                (content.getSysex() == null || content.getSysex().isEmpty()) &&
                (content.getParameterized() == null || !content.getParameterized()) &&
                (content.getParameterizedFunction() == null || content.getParameterizedFunction().isEmpty());
    }
}
