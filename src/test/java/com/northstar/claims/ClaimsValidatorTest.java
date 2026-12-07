package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import org.junit.Test;
import com.northstar.claims.util.ClaimsValidator;

/** Verifies the field checks shared by import jobs and form beans. */
public class ClaimsValidatorTest {

    private final ClaimsValidator validator = new ClaimsValidator();

    @Test
    public void newValidatorIsValidWithNoMessages() {
        assertTrue(validator.valid());
        assertTrue(validator.messages().isEmpty());
        assertEquals("", validator.firstMessage());
    }

    @Test
    public void requiredRejectsNullAndBlank() {
        assertTrue(validator.required("claimant", "Pat"));
        assertFalse(validator.required("claimant", null));
        assertFalse(validator.required("lossDate", "   "));
        assertEquals("claimant is required", validator.firstMessage());
        assertEquals(2, validator.messages().size());
        assertEquals("lossDate is required", validator.messages().get(1));
    }

    @Test
    public void numberAcceptsDecimalsAndRejectsText() {
        assertTrue(validator.number("amount", "12.50"));
        assertTrue(validator.number("amount", "-3"));
        assertFalse(validator.number("amount", "12,50"));
        assertFalse(validator.number("amount", null));
        assertEquals("amount must be numeric", validator.firstMessage());
        assertEquals(2, validator.messages().size());
    }

    @Test
    public void integerRejectsDecimalsAndOverflow() {
        assertTrue(validator.integer("claimId", "119"));
        assertFalse(validator.integer("claimId", "1.5"));
        assertFalse(validator.integer("claimId", "99999999999"));
        assertFalse(validator.integer("claimId", null));
        assertEquals("claimId must be an integer", validator.firstMessage());
        assertEquals(3, validator.messages().size());
    }

    @Test
    public void dateRequiresBrowserPattern() {
        assertTrue(validator.date("lossDate", "03/15/2019"));
        assertFalse(validator.date("lossDate", "yesterday"));
        assertEquals("lossDate must be a date", validator.firstMessage());
    }

    @Test
    public void lengthAllowsNullAndExactMaximum() {
        assertTrue(validator.length("description", null, 3));
        assertTrue(validator.length("description", "abc", 3));
        assertFalse(validator.length("description", "abcd", 3));
        assertEquals("description is too long", validator.firstMessage());
    }

    @Test
    public void messagesReturnsDefensiveCopy() {
        validator.required("claimant", "");
        List copy = validator.messages();
        copy.clear();
        assertEquals(1, validator.messages().size());
        assertFalse(validator.valid());
    }

    @Test
    public void clearResetsValidity() {
        validator.required("claimant", null);
        validator.clear();
        assertTrue(validator.valid());
        assertEquals("", validator.firstMessage());
    }

    @Test
    public void summaryReportsValidityAndErrorCount() {
        assertEquals("valid=true, errors=0", validator.summary());
        validator.required("claimant", null);
        validator.number("amount", "x");
        assertEquals("valid=false, errors=2", validator.summary());
    }

    @Test
    public void ageInDaysCountsWholeDaysBetweenDatabaseDates() {
        assertEquals(30, validator.ageInDays("2019-01-01", "2019-01-31"));
        assertEquals(0, validator.ageInDays("2019-01-15", "2019-01-15"));
        assertEquals(-14, validator.ageInDays("2019-01-15", "2019-01-01"));
    }

    @Test
    public void ageInDaysReturnsZeroForUnparseableDates() {
        assertEquals(0, validator.ageInDays("01/15/2019", "2019-01-31"));
        assertEquals(0, validator.ageInDays(null, "2019-01-31"));
        assertTrue(validator.valid());
    }
}
