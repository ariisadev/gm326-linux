import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import ghidra.program.model.symbol.Symbol;
import ghidra.program.model.listing.Function;
import ghidra.program.model.symbol.Reference;
import java.io.PrintWriter;

public class Lighting extends GhidraScript {
    public void run() throws Exception {
        DecompInterface decompiler = new DecompInterface();
        decompiler.openProgram(currentProgram);
        PrintWriter out = new PrintWriter(getScriptArgs()[0]);
        try {
            for (Symbol symbol : currentProgram.getSymbolTable().getAllSymbols(true)) {
                String name = symbol.getName();
                if (!(name.contains("SetLightModeColor") || name.contains("SetKeyColor")
                    || name.contains("SetLightModeData") || name.contains("SetLightSpeed")
                    || name.contains("ResetAllItemsColor"))) continue;
                Function function = getFunctionAt(symbol.getAddress());
                if (function == null) continue;
                out.println("\n=== " + name + " @ " + symbol.getAddress() + " ===");
                for (Reference ref : getReferencesTo(symbol.getAddress())) {
                    out.println("Reference from " + ref.getFromAddress());
                }
                var result = decompiler.decompileFunction(function, 60, monitor);
                if (result.decompileCompleted()) out.println(result.getDecompiledFunction().getC());
                else out.println(result.getErrorMessage());
            }
        } finally {
            out.close();
            decompiler.dispose();
        }
    }
}
