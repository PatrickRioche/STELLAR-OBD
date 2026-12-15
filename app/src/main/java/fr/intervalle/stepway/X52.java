package fr.intervalle.stepway;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import static fr.intervalle.stepway.Elm.fail;

/** Narrow X52 profile. No VIN, fault clearing, odometer writing or editing of intervals. */
final class X52 {
    interface Events {
        void progress(String label);
        // Must refuse if foreground, user approval or durable pre-send marker is lost.
        void beforeSend() throws IOException;
    }
    interface Clock { long millis(); }

    static final class Reading {
        private final byte[] id;
        final int maxKm, maxDays, km, days, tenths;
        final long time;
        Reading(byte[] id, int maxKm, int maxDays, int km, int days, int tenths, long time) {
            this.id=id.clone(); this.maxKm=maxKm; this.maxDays=maxDays;
            this.km=km; this.days=days; this.tenths=tenths; this.time=time;
        }
        String version() { return String.format(Locale.ROOT,"%02X.%02X",id[18]&255,id[19]&255); }
        String voltage() { return String.format(Locale.FRANCE,"%.1f V",tenths/10.0); }
        boolean full() { return km == maxKm && days == maxDays; }
        boolean fresh(long now) { return now >= time && now - time <= 180_000; }
        boolean sameSettings(Reading r) {
            return Arrays.equals(id,r.id) && maxKm==r.maxKm && maxDays==r.maxDays;
        }
    }

    private final Elm elm;
    private final Events event;
    private final Clock clock;
    private boolean started;
    X52(Elm.Port port, Events event, Clock clock) {
        this.elm = new Elm(port); this.event=event; this.clock=clock;
    }

    private static int u16(byte[] p, int i) { return (p[i]&255)*256+(p[i+1]&255); }

    static String signature(byte[] id) {
        return String.format(Locale.ROOT, "D%d · S%02X%02X%02X · %04X · %04X",
            id[7]&255,id[8]&255,id[9]&255,id[10]&255,u16(id,16),u16(id,18));
    }

    private byte[] identify() throws IOException {
        byte[] id=elm.request("2180","6180",26);
        int d=id[7]&255, version=u16(id,18);
        boolean edition=(d==22 && version==0x1300) || (d==26 && version==0x1400)
                     || (d==30 && version==0x1500) || (d==34 && version==0x1600);
        if (!edition || id[8]!='0' || id[9]!='9' || id[10]!='6' || u16(id,16)!=0x0052)
            throw fail("Compteur non pris en charge ("+signature(id)+").");
        return id;
    }

    private int field(int index) throws IOException {
        String suffix="020"+index;
        return u16(elm.request("22"+suffix, "62"+suffix, 5),3);
    }

    private Reading counters(byte[] id, int volts) throws IOException {
        int maxKm=field(1), maxDays=field(2), km=field(3), days=field(4);
        // Local plausibility checks, never used to set a service interval.
        if (maxKm < 1000 || maxKm > 50000 || maxDays < 30 || maxDays > 1096 ||
            km > maxKm || days > maxDays)
            throw fail("Valeurs incohérentes ou indisponibles. Faites contrôler l’échéance sur le tableau de bord.");
        return new Reading(id,maxKm,maxDays,km,days,volts,clock.millis());
    }

    private void stopped() throws IOException {
        elm.engine();
        if (u16(elm.request("010C","410C",4),2)!=0)
            throw fail("Moteur en marche. Stationnez, coupez le moteur et remettez uniquement le contact.");
        if (elm.request("010D","410D",3)[2]!=0)
            throw fail("Véhicule en mouvement. Stationnez avant toute intervention.");
    }

    private int voltage() throws IOException {
        int volts=elm.voltageTenths();
        if (volts < 120 || volts > 148)
            throw fail(String.format(Locale.FRANCE,"Tension hors plage (%.1f V). Vérifiez la batterie et le boîtier.",volts/10.0));
        return volts;
    }

    Reading read() throws IOException { return transact(null); }

    Reading resetAfterConfirmation(Reading previous) throws IOException {
        if (previous==null || previous.full() || !previous.fresh(clock.millis()))
            throw fail("Relisez le compteur avant de confirmer.");
        return transact(previous);
    }

    private Reading transact(Reading previous) throws IOException {
        if (started) throw fail("Session déjà utilisée.");
        started=true;
        event.progress("Initialisation du Vgate");
        elm.open();
        voltage();
        event.progress("Contrôle de l’arrêt du véhicule");
        long start=clock.millis();
        stopped();
        event.progress("Identification du compteur");
        elm.cluster();
        byte[] ses=elm.request("10C0","50C0",0);
        if (ses.length!=2 && ses.length!=6) throw fail("Session de diagnostic inattendue.");
        byte[] id=identify();
        event.progress("Lecture des échéances");
        Reading now=counters(id,voltage());
        if (previous==null) {
            closeSession();
            return now;
        }
        if (!previous.sameSettings(now) || previous.km!=now.km || previous.days!=now.days ||
            now.full() || !previous.fresh(clock.millis()))
            throw fail("Le compteur, l’échéance ou la validité de la lecture a changé. Relisez le compteur.");
        if (clock.millis()-start > 8000 || clock.millis()<start)
            throw fail("La liaison est trop lente pour garantir un contrôle récent. Relisez le compteur.");
        event.beforeSend();
        // One attempt. Never repeat this command, even if the reply is lost.
        elm.request("310200", "710200", 3);
        event.progress("Vérification de la nouvelle échéance");
        try { Thread.sleep(500); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw fail("Vérification interrompue."); }
        Reading after=counters(identify(),voltage());
        closeSession();
        if (!now.sameSettings(after) || !after.full())
            throw fail("La relecture ne confirme pas le retour aux valeurs initiales.");
        return after;
    }

    private void closeSession() {
        // Best effort after an unambiguous exchange. On communication errors
        // close the transport and let the temporary diagnostic session expire.
        try { elm.request("1081","5081",0); } catch (IOException ignored) { }
    }
}
