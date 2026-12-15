package fr.intervalle.stepway;

import java.io.IOException;
import java.util.HexFormat;

public final class ElmTest {
    private static void check(String raw, String expected) throws IOException {
        String actual = HexFormat.of().formatHex(Elm.parse("7E8", raw));
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }

    public static void main(String[] args) throws IOException {
        check("7E803410D0000000000", "410d00");
        check("7E81008010203040506\n7E8210708", "0102030405060708");
        for (String invalid : new String[] {
                "7E903410D00", "7E803410D", "7E81008010203040506",
                "7E81008010203040506\n7E8220708", "7E80100\n7E80100"
        }) {
            try {
                Elm.parse("7E8", invalid);
                throw new AssertionError(invalid);
            } catch (IOException expected) {
                // Invalid frames must be rejected.
            }
        }
        System.out.println("7 tests CAN/ISO-TP OK");
    }
}
