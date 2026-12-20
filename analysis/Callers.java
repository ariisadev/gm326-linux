import ghidra.app.script.GhidraScript;
import ghidra.app.decompiler.DecompInterface;
import ghidra.program.model.listing.Function;
import ghidra.program.model.symbol.Reference;
import ghidra.program.model.address.Address;
import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.HashSet;

public class Callers extends GhidraScript {
    public void run() throws Exception {
        record Item(Function function, int depth) {}
        var queue = new ArrayDeque<Item>();
        var seen = new HashSet<Address>();
        Function root = getFunctionAt(toAddr(getScriptArgs()[0]));
        if (root == null) throw new Exception("Function missing");
        queue.add(new Item(root, 0));
        var decompiler = new DecompInterface();
        decompiler.openProgram(currentProgram);
        try (var out = new PrintWriter(getScriptArgs()[1])) {
            while (!queue.isEmpty() && seen.size() < 60 && !monitor.isCancelled()) {
                var item = queue.remove();
                var function = item.function();
                if (!seen.add(function.getEntryPoint())) continue;
                out.println("=== " + function.getName() + " @ " + function.getEntryPoint() + " depth " + item.depth() + " ===");
                for (Reference ref : getReferencesTo(function.getEntryPoint())) {
                    Function caller = getFunctionContaining(ref.getFromAddress());
                    out.println("Reference " + ref.getFromAddress() + " " + ref.getReferenceType()
                        + " in " + (caller == null ? "data" : caller.getName() + " @ " + caller.getEntryPoint()));
                    if (caller == null && item.depth() == 0) {
                        for (Reference tableRef : getReferencesTo(ref.getFromAddress())) {
                            var owner = getFunctionContaining(tableRef.getFromAddress());
                            out.println("Table reference " + tableRef.getFromAddress() + " "
                                + tableRef.getReferenceType() + " in "
                                + (owner == null ? "data" : owner.getName() + " @ " + owner.getEntryPoint()));
                        }
                    }
                    if (caller != null && ref.getReferenceType().isCall() && item.depth() < 3)
                        queue.add(new Item(caller, item.depth() + 1));
                }
                var result = decompiler.decompileFunction(function, 60, monitor);
                if (result.decompileCompleted()) out.println(result.getDecompiledFunction().getC());
            }
        } finally {
            decompiler.dispose();
        }
    }
}
