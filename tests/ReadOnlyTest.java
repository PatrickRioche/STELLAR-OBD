package fr.intervalle.stepway;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public final class ReadOnlyTest {
    interface Checked { void run() throws IOException; }
    static void denied(Checked c) throws IOException {
        try { c.run(); } catch(IOException expected) { return; }
        throw new AssertionError("Expected IOException");
    }
    static void check(boolean value) {
        if (!value) throw new AssertionError("Check failed");
    }
    static final class Fake implements Elm.Port {
        final List<String> sent=new ArrayList<>();
        boolean moving, badId, badVoltage, badCounter, running, negative;
        static String single(String id,String data) {
            return id+String.format("%02X",data.length()/2)+data;
        }
        static String multi(byte[] bytes) {
            StringBuilder result=new StringBuilder("76310"+String.format("%02X",bytes.length));
            result.append(HexFormat.of().withUpperCase().formatHex(bytes,0,6));
            for(int i=6,seq=1;i<bytes.length;i+=7,seq++) {
                result.append("\n763").append(String.format("%02X",0x20+seq));
                result.append(HexFormat.of().withUpperCase().formatHex(bytes,i,Math.min(i+7,bytes.length)));
            }
            return result.toString();
        }
        @Override public String exchange(String command) throws IOException {
            ReadOnlyPolicy.requireAllowed(command); sent.add(command);
            switch(command) {
                case "ATZ": return "ELM327 v1.5";
                case "ATRV": return badVoltage?"11.0V":"12.6V";
                case "010C": return single("7E8",running?"410C1000":"410C0000");
                case "010D": return single("7E8",moving?"410D01":"410D00");
                case "10C0": return single("763","50C0");
                case "1081": return single("763","5081");
                case "2180":
                    byte[] id=new byte[26];
                    id[0]=0x61; id[1]=(byte)0x80; id[7]=(byte)(badId?1:22);
                    id[8]='0'; id[9]='9'; id[10]='6'; id[17]=0x52; id[18]=0x13;
                    return multi(id);
                case "220201": return single("763","6202013A98");
                case "220202": return single("763","620202016D");
                case "220203": return single("763",negative?"7F2231":badCounter?"620203FFFF":"6202031F40");
                case "220204": return single("763","62020400B4");
                default:
                    if (command.startsWith("AT")) return "OK";
                    throw new AssertionError(command);
            }
        }
        X52 profile() { return new X52(this,s->{},()->1000L); }
    }

    public static void main(String[] args) throws IOException {
        Fake normal=new Fake();
        X52 profile=normal.profile(); X52.Reading value=profile.read();
        check(value.maxKm==15000 && value.maxDays==365 && value.km==8000 && value.days==180);
        check(value.tenths==126 && "13.00".equals(value.version()));
        check(normal.sent.get(normal.sent.size()-1).equals("1081"));
        int n=normal.sent.size();
        denied(()->profile.resetAfterConfirmation(value)); check(normal.sent.size()==n);
        denied(()->normal.profile().resetAfterConfirmation(value)); check(normal.sent.size()==n);
        denied(()->normal.profile().resetAfterConfirmation(null)); check(normal.sent.size()==n);
        denied(profile::read); check(normal.sent.size()==n);
        Elm elm=new Elm(normal); elm.cluster(); n=normal.sent.size();
        denied(()->elm.request("310200","710200",3)); check(normal.sent.size()==n);
        for(String invalid:new String[]{"310200","04","2EF190","1101","ATSH7DF","010C\r310200","",null})
            denied(()->ReadOnlyPolicy.requireAllowed(invalid));
        Fake moving=new Fake(); moving.moving=true;
        denied(()->moving.profile().read()); check(!moving.sent.contains("10C0"));
        Fake running=new Fake(); running.running=true;
        denied(()->running.profile().read()); check(!running.sent.contains("10C0"));
        Fake low=new Fake(); low.badVoltage=true;
        denied(()->low.profile().read()); check(!low.sent.contains("010C"));
        Fake id=new Fake(); id.badId=true;
        denied(()->id.profile().read()); check(!id.sent.contains("220201"));
        Fake counter=new Fake(); counter.badCounter=true;
        denied(()->counter.profile().read());
        Fake negative=new Fake(); negative.negative=true;
        denied(()->negative.profile().read());
        System.out.println("Lecture simulée, refus d’écriture, garde-fous et erreurs : OK");
    }
}
