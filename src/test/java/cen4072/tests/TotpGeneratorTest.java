package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import cen4072.framework.TotpGenerator;

//unit test for totp code gen, check against offic rfc (2fa)
public class TotpGeneratorTest {
    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test(description = "Matches the RFC 6238 SHA-1 vectors (8 digits)")
    public void matchesRfcVectors() {
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 8), "94287082");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 1111111109L, 8), "07081804");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 20000000000L, 8), "65353130");
    }

    @Test(description = "Boundary: same code inside a 30s window with new code at edge")
    public void windowBoundary(){
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 30L, 6), TotpGenerator.codeAt(RFC_SECRET, 59L, 6));
        assertNotEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 6), TotpGenerator.codeAt(RFC_SECRET, 60L, 6));
    }
}
