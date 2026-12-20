import ghidra.app.script.GhidraScript;
import ghidra.program.model.symbol.Reference;
import ghidra.program.model.listing.Function;
import java.io.PrintWriter;

public class ColorReferences extends GhidraScript {
    public void run() throws Exception {
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            for (var symbol : currentProgram.getSymbolTable().getAllSymbols(true)) {
                if (!(symbol.getName().contains("SetKeyColor") ||
                      symbol.getName().contains("SetLightModeColor") ||
                      symbol.getName().contains("SetLightModeData"))) continue;
                out.println(symbol.getName() + " @ " + symbol.getAddress());
                for (Reference reference : getReferencesTo(symbol.getAddress())) {
                    Function owner = getFunctionContaining(reference.getFromAddress());
                    out.println(reference.getFromAddress() + " " + reference.getReferenceType()
                        + " " + (owner == null ? "data" : owner.getEntryPoint().toString()));
                }
            }
        }
    }
}
