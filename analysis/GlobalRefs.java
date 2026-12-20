import ghidra.app.script.GhidraScript;
import java.io.PrintWriter;

public class GlobalRefs extends GhidraScript {
    public void run() throws Exception {
        try (var out = new PrintWriter(getScriptArgs()[0])) {
            for (int i = 1; i < getScriptArgs().length; i++) {
                var address = toAddr(getScriptArgs()[i]);
                out.println(address + " value " + getInt(address));
                for (var ref : getReferencesTo(address)) {
                    var owner = getFunctionContaining(ref.getFromAddress());
                    out.println(ref.getFromAddress() + " " + ref.getReferenceType() + " "
                        + (owner == null ? "data" : owner.getEntryPoint().toString()));
                }
            }
        }
    }
}
