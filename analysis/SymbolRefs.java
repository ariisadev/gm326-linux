import ghidra.app.script.GhidraScript;
import java.io.PrintWriter;

public class SymbolRefs extends GhidraScript {
    public void run() throws Exception {
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            for (var symbol : currentProgram.getSymbolTable().getAllSymbols(true)) {
                if (java.util.Arrays.stream(getScriptArgs()).skip(1).noneMatch(symbol.getName()::equals)) continue;
                out.println(symbol.getName() + " @ " + symbol.getAddress());
                for (var ref : getReferencesTo(symbol.getAddress())) {
                    var fn = getFunctionContaining(ref.getFromAddress());
                    out.println("  " + ref.getFromAddress() + " " + ref.getReferenceType() + " " +
                        (fn == null ? "data" : fn.getEntryPoint().toString()));
                }
            }
        }
    }
}
