package fr.intervalle.stepway;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/** Exact allowlist; no arbitrary commands, CAN writes, service reset or DTC clearing. */
final class ReadOnlyPolicy {
    private static final List<String> ALLOWED = Arrays.asList(
        "ATZ","ATE0","ATL0","ATM0","ATTP6","ATH1","ATCAF1","ATCFC1","ATST64","ATAT1",
        "ATRV","ATSH7E0","ATCRA7E8","ATSH743","ATCRA763","ATFCSH743","ATFCSD300000","ATFCSM1",
        "010C","010D","10C0","1081","2180","220201","220202","220203","220204"
    );
    static void requireAllowed(String command) throws IOException {
        if (command == null || !ALLOWED.contains(command))
            throw Elm.fail("Commande hors liste de lecture bloquée.");
    }
    private ReadOnlyPolicy() {}
}
