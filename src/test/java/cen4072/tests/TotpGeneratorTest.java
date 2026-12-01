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

    @Test(description = "positive: matches the rfc 6238 example codes (8 digits)")
    public void matchesRfcVectors() {
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 8), "94287082");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 1111111109L, 8), "07081804");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 20000000000L, 8), "65353130");
    }

    @Test(description = "boundary: same code inside a 30s window with new code at edge")
    public void windowBoundary(){
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 30L, 6), TotpGenerator.codeAt(RFC_SECRET, 59L, 6));
        assertNotEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 6), TotpGenerator.codeAt(RFC_SECRET, 60L, 6));
    }

    @Test(description = "positive: current code is always 6 digits, keeps leading zeros")
    public void currentCodeIsSixDigits() {
        assertTrue(TotpGenerator.currentCode(RFC_SECRET).matches("\\d{6}"));
        // this one starts with a 0, make sure it doesnt get dropped
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 1111111109L, 6), "081804");
    }

    @Test(description = "boundary: setup key typed with spaces or lowercase gives same code")
    public void secretFormattingIsNormalized() {
        assertEquals(TotpGenerator.codeAt("gezd gnbv gy3t qojq gezd gnbv gy3t qojq", 59L, 8), "94287082");
    }

    @Test(description = "negative: empty or garbage secret throws an error")
    public void invalidSecretsRejected() {
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt(null, 59L, 6));
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt("   ", 59L, 6));
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt("NOT-BASE32-189!", 59L, 6));
    }
}
