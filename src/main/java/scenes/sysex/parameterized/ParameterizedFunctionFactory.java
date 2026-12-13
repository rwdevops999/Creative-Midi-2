package scenes.sysex.parameterized;

import lombok.Getter;

import java.util.function.Function;

public class ParameterizedFunctionFactory {
    @Getter
    private static final ParameterizedFunctionFactory instance = new ParameterizedFunctionFactory();

    private ParameterizedFunctionFactory() {
    }

    public Function<Integer, Parameter> getParameterizedFunction(String name) {
        return (Function<Integer, Parameter>) ParameterizedFunctions.getParaFunctions().stream().filter(f -> f.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }
}
