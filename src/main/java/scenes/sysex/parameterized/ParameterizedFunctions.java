package scenes.sysex.parameterized;

import entity.NameEntity;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

public class ParameterizedFunctions {
    @Getter
    private static final List<NameEntity> paraFunctions = new ArrayList<>();

    static {
        paraFunctions.add(new TempoFunction("Tempo"));
    }
}
