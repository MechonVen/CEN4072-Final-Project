package cen4072.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

import cen4072.framework.TotpGenerator;

/**
 * Supporting unit tests (no browser) for the TOTP code generator, checked against
 * the official RFC 6238 test vectors. Not one of the 8 GitHub test classes.
 * The secret here is the public RFC example key, not a real account secret.
 */
public class TotpGeneratorTest {

    /** Base32 of the ASCII string "12345678901234567890" from RFC 6238 Appendix B. */
    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test(description = "Matches the RFC 6238 SHA-1 vectors (8 digits)")
    public void matchesRfcVectors() {
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 8), "94287082");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 1111111109L, 8), "07081804");
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 20000000000L, 8), "65353130");
    }

    @Test(description = "Boundary: codes are the same within a 30s window and change at the edge")
    public void windowBoundary() {
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 30L, 6), TotpGenerator.codeAt(RFC_SECRET, 59L, 6));
        assertNotEquals(TotpGenerator.codeAt(RFC_SECRET, 59L, 6), TotpGenerator.codeAt(RFC_SECRET, 60L, 6));
    }

    @Test(description = "Current code is exactly 6 digits, keeping leading zeros")
    public void currentCodeIsSixDigits() {
        assertTrue(TotpGenerator.currentCode(RFC_SECRET).matches("\\d{6}"));
        assertEquals(TotpGenerator.codeAt(RFC_SECRET, 1111111109L, 6), "081804");
    }

    @Test(description = "Setup keys typed with spaces or lowercase give the same code")
    public void secretFormattingIsNormalized() {
        assertEquals(TotpGenerator.codeAt("gezd gnbv gy3t qojq gezd gnbv gy3t qojq", 59L, 8), "94287082");
    }

    @Test(description = "Negative: missing or non-base32 secrets are rejected")
    public void invalidSecretsRejected() {
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt(null, 59L, 6));
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt("   ", 59L, 6));
        assertThrows(IllegalArgumentException.class, () -> TotpGenerator.codeAt("NOT-BASE32-189!", 59L, 6));
    }
}
