package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.ReportDAO;

/** Verifies the aggregates behind the management report screens. */
public class ReportDaoTest {

    private final ReportDAO dao = new ReportDAO();

    @BeforeClass
    public static void seed() throws Exception {
        TestDatabase.reset();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    private static double number(Map row, String key) {
        return ((Double) row.get(key)).doubleValue();
    }

    @Test
    public void openClaimsByAdjusterGroupsOpenAndInvestigatingClaims() throws Exception {
        List rows = dao.openClaimsByAdjuster();
        assertEquals(2, rows.size());
        Map first = (Map) rows.get(0);
        assertEquals("adjuster1", first.get("adjuster"));
        assertEquals(24.0, number(first, "openCount"), 0.0);
        assertEquals(25404.0, number(first, "reserveTotal"), 0.0);
        Map second = (Map) rows.get(1);
        assertEquals("adjuster2", second.get("adjuster"));
        assertEquals(24.0, number(second, "openCount"), 0.0);
        assertEquals(25428.0, number(second, "reserveTotal"), 0.0);
    }

    @Test
    public void lossRatioByLineReturnsOneRowPerLineInNameOrder() throws Exception {
        List rows = dao.lossRatioByLine();
        assertEquals(4, rows.size());
        assertEquals("AUTO", ((Map) rows.get(0)).get("lineOfBusiness"));
        assertEquals("COMMERCIAL_PROPERTY", ((Map) rows.get(1)).get("lineOfBusiness"));
        assertEquals("GENERAL_LIABILITY", ((Map) rows.get(2)).get("lineOfBusiness"));
        assertEquals("HOMEOWNERS", ((Map) rows.get(3)).get("lineOfBusiness"));
    }

    @Test
    public void lossRatioIsLossTotalOverPremiumTotal() throws Exception {
        List rows = dao.lossRatioByLine();
        for (int i = 0; i < rows.size(); i++) {
            Map row = (Map) rows.get(i);
            double premium = number(row, "premiumTotal");
            assertTrue(premium > 0);
            assertTrue(number(row, "lossTotal") > 0);
            assertEquals(number(row, "lossTotal") / premium,
                    number(row, "lossRatio"), 0.0000001);
        }
    }

    @Test
    public void agedClaimsBucketsUnresolvedClaimsByReportedDate() throws Exception {
        List rows = dao.agedClaims();
        assertEquals(4, rows.size());
        String[] buckets = { "0_30", "31_60", "61_90", "91_PLUS" };
        double claims = 0;
        for (int i = 0; i < buckets.length; i++) {
            Map row = (Map) rows.get(i);
            assertEquals(buckets[i], row.get("bucket"));
            assertTrue(number(row, "claimCount") > 0);
            assertTrue(number(row, "reserveTotal") > 0);
            claims += number(row, "claimCount");
        }
        assertEquals(72.0, claims, 0.0);
    }

    @Test
    public void claimCountsGroupsByStatusInRequestedOrder() throws Exception {
        List rows = dao.claimCounts("status");
        String[] statuses = { "APPROVED", "CLOSED", "DENIED", "INVESTIGATING", "OPEN" };
        assertEquals(statuses.length, rows.size());
        for (int i = 0; i < statuses.length; i++) {
            Map row = (Map) rows.get(i);
            assertEquals(statuses[i], row.get("status"));
            assertEquals(24.0, number(row, "count"), 0.0);
        }
        List descending = dao.claimCounts("status desc");
        assertEquals("OPEN", ((Map) descending.get(0)).get("status"));
    }

    @Test
    public void claimCountsRejectsUnknownOrderColumn() throws Exception {
        try {
            dao.claimCounts("no_such_column");
            fail("Expected an invalid order column to fail");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }
}
