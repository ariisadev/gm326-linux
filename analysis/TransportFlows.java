import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import java.io.PrintWriter;
import java.util.TreeMap;

public class TransportFlows extends GhidraScript {
    public void run() throws Exception {
        var functions = new TreeMap<String, ghidra.program.model.listing.Function>();
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            for (int i = 1; i < getScriptArgs().length; i++) {
                var target = toAddr(getScriptArgs()[i]);
                for (var ref : getReferencesTo(target)) {
                    var fn = getFunctionContaining(ref.getFromAddress());
                    if (fn != null && ref.getReferenceType().isCall()) {
                        out.println("CALL " + ref.getFromAddress() + " -> " + target + " in " + fn.getEntryPoint());
                        functions.put(fn.getEntryPoint().toString(), fn);
                    }
                }
            }
            var dc = new DecompInterface();
            dc.openProgram(currentProgram);
            try {
                for (var fn : functions.values()) {
                    out.println("=== " + fn.getEntryPoint());
                    var r = dc.decompileFunction(fn, 45, monitor);
                    if (r.decompileCompleted()) out.println(r.getDecompiledFunction().getC());
                }
            } finally { dc.dispose(); }
        }
    }
}
