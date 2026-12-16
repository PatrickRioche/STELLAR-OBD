package fr.intervalle.stepway;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only the two supported physical CAN addresses are ever used. ATH1 keeps both
 * the CAN identifier and the ISO-TP PCI on every line of a response. */
final class Elm {
    interface Port {
        /** One nonempty command. Returns ASCII preceding the next ELM '>' prompt. */
        String exchange(String command) throws IOException;
    }
    private final Port port;
    private static final Pattern VOLTS = Pattern.compile("^([0-9]{1,2}(?:[.,][0-9]{1,2})?)V$");
    private static final Pattern ID = Pattern.compile("(ELM32[79]|OBDLINK|STN[0-9]|VLINKER|VGATE).*");
    private String rx = "";

    Elm(Port p) { port = p; }

    private String ask(String cmd) throws IOException {
        ReadOnlyPolicy.requireAllowed(cmd);
        String raw = port.exchange(cmd);
        if (raw == null || raw.length() > 2048) throw fail("Réponse du boîtier invalide.");
        StringBuilder clean = new StringBuilder();
        for (String line : raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")) {
            String s = line.replace(" ", "").replace("\t", "");
            if (s.isEmpty() || (clean.length() == 0 && s.equals(cmd))) continue;
            if (clean.length() != 0) clean.append('\n');
            clean.append(s);
        }
        if (clean.length() == 0) throw fail("Réponse vide du boîtier.");
        return clean.toString();
    }

    private void ok(String cmd) throws IOException {
        if (!"OK".equals(ask(cmd)))
            throw fail("Commande " + cmd + " refusée. Ce boîtier doit accepter les réglages CAN de l’ELM327.");
    }

    void open() throws IOException {
        String banner = ask("ATZ"); // resets the adapter, never the ECU
        if (!ID.matcher(banner).matches())
            throw fail("Boîtier non reconnu. Sélectionnez votre adaptateur OBD compatible ELM327.");
        for (String c : new String[]{"ATE0", "ATL0", "ATM0", "ATTP6", "ATH1", "ATCAF1",
                                   "ATCFC1", "ATST64", "ATAT1"}) ok(c);
    }

    int voltageTenths() throws IOException {
        Matcher m = VOLTS.matcher(ask("ATRV"));
        if (!m.matches()) throw fail("Le boîtier ne fournit pas de tension exploitable.");
        return (int)Math.round(10 * Double.parseDouble(m.group(1).replace(',', '.')));
    }

    void engine() throws IOException {
        ok("ATSH7E0");
        ok("ATCRA7E8");
        rx = "7E8";
    }

    void cluster() throws IOException {
        ok("ATSH743");
        ok("ATCRA763");
        ok("ATFCSH743");
        ok("ATFCSD300000");
        ok("ATFCSM1");
        rx = "763";
    }

    byte[] request(String cmd, String prefix, int length) throws IOException {
        if (rx.equals("7E8")) {
            if (!(cmd.equals("010C") || cmd.equals("010D"))) throw fail("Requête moteur bloquée.");
        } else if (rx.equals("763")) {
            if (!cmd.matches("10C0|1081|2180|22020[1-4]")) throw fail("Requête compteur bloquée.");
        } else throw fail("Adresse non sélectionnée.");
        String raw = ask(cmd);
        if (raw.contains("NODATA") || raw.contains("UNABLETOCONNECT") || raw.contains("CANERROR"))
            throw fail((rx.equals("763") ? "Le compteur" : "Le moteur") +
                " ne répond pas (" + cmd + "). Vérifiez le contact et la compatibilité CAN du boîtier.");
        byte[] p = parse(rx, raw);
        if (p.length >= 3 && (p[0] & 255) == 0x7F)
            throw fail(String.format(Locale.ROOT, "Réponse négative du véhicule (%s, code %02X).", cmd, p[2] & 255));
        if ((length != 0 && p.length != length) || p.length * 2 < prefix.length())
            throw fail("Taille de réponse inattendue (" + cmd + ").");
        for (int i=0; i<prefix.length()/2; i++)
            if ((p[i] & 255) != Integer.parseInt(prefix.substring(i*2, i*2+2),16))
                throw fail("Réponse inattendue (" + cmd + ").");
        return p;
    }

    /** Single coherent ISO-TP transfer. Reject foreign, out-of-order, duplicate
     * and incomplete frames, including a positive reply following an error. */
    static byte[] parse(String id, String raw) throws IOException {
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        int expected = -1, seq = 1;
        for (String line : raw.split("\n")) {
            if (!line.startsWith(id) || line.length() < 7 || line.length() > 19 ||
                    (line.length() & 1) != 1 || !line.matches("[0-9A-F]+"))
                throw fail("Réponse CAN illisible ou adresse inattendue. Lecture interrompue.");
            byte[] frame = new byte[(line.length()-3)/2];
            for (int i=0; i<frame.length; i++) frame[i]=(byte)Integer.parseInt(line.substring(3+2*i,5+2*i),16);
            int pci = frame[0] & 255;
            int start = 1;
            if (expected < 0) {
                if (pci > 0 && pci < 8) expected = pci;
                else if (pci == 0x10 && frame.length == 8) {
                    start = 2;
                    expected = frame[1] & 255;
                    if (expected < 8 || expected > 64) throw fail("Longueur ISO-TP invalide.");
                } else throw fail("Première trame CAN inattendue.");
            } else if (payload.size() >= expected || pci != 0x20 + seq++) {
                throw fail("Réponse CAN en double ou désordonnée.");
            }
            int n = Math.min(expected - payload.size(), 8 - start);
            if (frame.length < n + start) throw fail("Trame CAN incomplète.");
            payload.write(frame, start, n);
        }
        if (payload.size() != expected) throw fail("Identification incomplète. Vérifiez le support multi-trame du Vgate.");
        return payload.toByteArray();
    }
    static IOException fail(String why) { return new IOException(why); }
}
