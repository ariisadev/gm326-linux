import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import ghidra.program.model.symbol.Symbol;
import ghidra.program.model.symbol.Reference;
import ghidra.program.model.listing.Function;
import java.io.PrintWriter;
import java.util.TreeMap;

public class Transport extends GhidraScript {
    public void run() throws Exception {
        TreeMap<String, Function> functions = new TreeMap<>();
        for (Symbol symbol : currentProgram.getSymbolTable().getAllSymbols(true)) {
            String name = symbol.getName();
            if (!(name.equals("WriteFile") || name.equals("ReadFile") ||
                  name.equals("CreateFileW") || name.equals("HidD_GetAttributes"))) continue;
            for (Reference reference : getReferencesTo(symbol.getAddress())) {
                Function function = getFunctionContaining(reference.getFromAddress());
                if (function != null && !function.isThunk()) {
                    functions.put(function.getEntryPoint().toString(), function);
                }
            }
        }
        DecompInterface decompiler = new DecompInterface();
        decompiler.openProgram(currentProgram);
        try (PrintWriter out = new PrintWriter(getScriptArgs()[0])) {
            for (Function function : functions.values()) {
                out.println("=== " + function.getName() + " @ " + function.getEntryPoint() + " ===");
                var result = decompiler.decompileFunction(function, 60, monitor);
                if (result.decompileCompleted()) out.println(result.getDecompiledFunction().getC());
            }
        } finally {
            decompiler.dispose();
        }
    }
}
