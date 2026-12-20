import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import java.io.PrintWriter;

public class Selected extends GhidraScript {
    public void run() throws Exception {
        var decompiler = new DecompInterface();
        decompiler.openProgram(currentProgram);
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            for (int i = 1; i < getScriptArgs().length; i++) {
                var function = getFunctionAt(toAddr(getScriptArgs()[i]));
                if (function == null) continue;
                out.println("=== " + function.getEntryPoint() + " ===");
                var result = decompiler.decompileFunction(function, 90, monitor);
                if (result.decompileCompleted()) out.println(result.getDecompiledFunction().getC());
            }
        } finally {
            decompiler.dispose();
        }
    }
}
