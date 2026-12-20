import ghidra.app.script.GhidraScript;
import java.io.PrintWriter;

public class SqlReferences extends GhidraScript {
    public void run() throws Exception {
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            var data = currentProgram.getListing().getDefinedData(true);
            while (data.hasNext()) {
                var item = data.next();
                if (!(item.getValue() instanceof String value) ||
                    !(value.contains("key_rgb") || value.contains("rgb_value"))) continue;
                out.println(item.getAddress() + " " + value);
                for (var ref : getReferencesTo(item.getAddress())) {
                    var fn = getFunctionContaining(ref.getFromAddress());
                    out.println("  " + ref.getFromAddress() + " " + (fn == null ? "data" : fn.getEntryPoint()));
                }
            }
        }
    }
}
