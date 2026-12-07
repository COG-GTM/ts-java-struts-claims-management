package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import org.junit.Test;
import com.northstar.claims.util.Utils;

/** Verifies the conversion helpers shared by the older request handlers. */
public class UtilsTest {

    private final Date march15 = new GregorianCalendar(2019, Calendar.MARCH, 15).getTime();

    @Test
    public void blankAndSafeTreatNullAsEmpty() {
        assertTrue(Utils.isBlank(null));
        assertTrue(Utils.isBlank(" \t "));
        assertFalse(Utils.isBlank(" x "));
        assertEquals("", Utils.safe(null));
        assertEquals("x", Utils.safe("x"));
    }

    @Test
    public void toIntReturnsZeroForBlankOrInvalid() {
        assertEquals(42, Utils.toInt("42"));
        assertEquals(-7, Utils.toInt("-7"));
        assertEquals(0, Utils.toInt(null));
        assertEquals(0, Utils.toInt("  "));
        assertEquals(0, Utils.toInt("4.2"));
    }

    @Test
    public void toDoubleReturnsZeroForBlankOrInvalid() {
        assertEquals(4.25, Utils.toDouble("4.25"), 0.0);
        assertEquals(0.0, Utils.toDouble(""), 0.0);
        assertEquals(0.0, Utils.toDouble("abc"), 0.0);
    }

    @Test
    public void formatMoneyAndRoundUseTwoDecimals() {
        assertEquals("1500.00", Utils.formatMoney(1500));
        assertEquals("0.10", Utils.formatMoney(0.1));
        assertEquals(12.35, Utils.round(12.345001), 0.0);
        assertEquals(-2.0, Utils.round(-2.004), 0.0);
    }

    @Test
    public void dateHelpersFormatParseAndShift() throws Exception {
        assertEquals("", Utils.formatDate(null));
        assertEquals("2019-03-15", Utils.formatDate(march15));
        assertEquals(march15, Utils.parseDate("03/15/2019"));
        assertEquals("2019-04-01", Utils.formatDate(Utils.addDays(march15, 17)));
        assertEquals("2019-03-10", Utils.formatDate(Utils.addDays(march15, -5)));
        assertEquals(74, Utils.dayOfYear(march15));
        Calendar calendar = Utils.calendar("12/31/2019");
        assertEquals(2019, calendar.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, calendar.get(Calendar.MONTH));
        assertEquals(31, calendar.get(Calendar.DAY_OF_MONTH));
    }

    @Test(expected = java.text.ParseException.class)
    public void parseDateRejectsDatabasePattern() throws Exception {
        Utils.parseDate("2019-03-15");
    }

    @Test
    public void caseAndTrimHelpersAreNullSafe() {
        assertEquals("ABC", Utils.upper("aBc"));
        assertEquals("", Utils.upper(null));
        assertEquals("abc", Utils.lower("ABC"));
        assertEquals("", Utils.lower(null));
        assertEquals("x y", Utils.trim("  x y "));
        assertEquals("", Utils.trim(null));
    }

    @Test
    public void equalsTextTreatsNullAsEmpty() {
        assertTrue(Utils.equalsText(null, ""));
        assertTrue(Utils.equalsText("OPEN", "OPEN"));
        assertFalse(Utils.equalsText("OPEN", "open"));
    }

    @Test
    public void defaultValueReplacesBlank() {
        assertEquals("fallback", Utils.defaultValue(null, "fallback"));
        assertEquals("fallback", Utils.defaultValue("  ", "fallback"));
        assertEquals("value", Utils.defaultValue("value", "fallback"));
    }

    @Test
    public void joinPadAndClaimNumber() {
        assertEquals("a, b, c", Utils.join(new ArrayList(Arrays.asList(new Object[] { "a", "b", "c" })), ", "));
        assertEquals("", Utils.join(new ArrayList(), ","));
        assertEquals("00042", Utils.pad(42, 5));
        assertEquals("123456", Utils.pad(123456, 5));
        assertEquals("CLM-00007", Utils.claimNumber(7));
    }

    @Test
    public void isPositiveExcludesZero() {
        assertTrue(Utils.isPositive(0.01));
        assertFalse(Utils.isPositive(0));
        assertFalse(Utils.isPositive(-1));
    }

    @Test
    public void factoriesReturnEmptyMutableCollections() {
        assertTrue(Utils.newList().isEmpty());
        assertTrue(Utils.newMap().isEmpty());
        assertTrue(Utils.newVector().isEmpty());
        assertEquals("claimId=7", Utils.logValue("claimId", new Integer(7)));
    }
}
