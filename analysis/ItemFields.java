import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import ghidra.program.model.scalar.Scalar;
import java.io.PrintWriter;

public class ItemFields extends GhidraScript {
    public void run() throws Exception {
        var dc = new DecompInterface();
        dc.openProgram(currentProgram);
        int candidates = 0;
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            var functions = currentProgram.getFunctionManager().getFunctions(true);
            while (functions.hasNext() && !monitor.isCancelled()) {
                var fn = functions.next();
                var ins = currentProgram.getListing().getInstructions(fn.getBody(), true);
                boolean field = false;
                while (ins.hasNext() && !field) {
                    var i = ins.next();
                    for (int n = 0; n < i.getNumOperands(); n++)
                        for (var op : i.getOpObjects(n))
                            if (op instanceof Scalar s && s.getUnsignedValue() == 0x2c) field = true;
                }
                if (!field) continue;
                candidates++;
                var r = dc.decompileFunction(fn, 30, monitor);
                if (!r.decompileCompleted()) continue;
                var c = r.getDecompiledFunction().getC();
                if (c.contains("+ 0x2c)") && (c.contains("+ 4)") || c.contains("+ 0x4)"))) {
                    out.println("=== " + fn.getName() + " @ " + fn.getEntryPoint());
                    out.println(c);
                }
            }
            out.println("Candidates " + candidates);
        } finally { dc.dispose(); }
    }
}
