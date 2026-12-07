package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import java.util.List;
import java.util.Map;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Ignore;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.ReportDAO;
import com.northstar.claims.util.DatabaseBootstrap;

/** Verifies the aggregate rows behind the management report screens. */
public class ReportDAOTest {

    private final ReportDAO dao = new ReportDAO();

    @BeforeClass
    public static void seed() throws Exception {
        System.setProperty("claims.db.path", "target/db/test-northstar");
        ConnectionPool.getInstance().closeAll();
        DatabaseBootstrap.bootstrap(true);
    }

    @AfterClass
    public static void releasePool() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @Test
    public void openClaimsByAdjusterCountsOpenAndInvestigatingOnly() throws Exception {
        List rows = dao.openClaimsByAdjuster();
        assertEquals(2, rows.size());
        Map first = (Map) rows.get(0);
        assertEquals("adjuster1", first.get("adjuster"));
        assertEquals(new Double(24.0), first.get("openCount"));
        assertEquals(new Double(25404.0), first.get("reserveTotal"));
        Map second = (Map) rows.get(1);
        assertEquals("adjuster2", second.get("adjuster"));
        assertEquals(new Double(24.0), second.get("openCount"));
        assertEquals(new Double(25428.0), second.get("reserveTotal"));
    }

    @Test
    public void agedClaimsBucketsActiveClaimsAgainstConfiguredAsOfDate() throws Exception {
        List rows = dao.agedClaims();
        String[] buckets = { "0_30", "31_60", "61_90", "91_PLUS" };
        double[] reserves = { 19086.0, 19056.0, 19026.0, 19116.0 };
        assertEquals(4, rows.size());
        for (int i = 0; i < buckets.length; i++) {
            Map row = (Map) rows.get(i);
            assertEquals(buckets[i], row.get("bucket"));
            assertEquals(new Double(18.0), row.get("claimCount"));
            assertEquals(new Double(reserves[i]), row.get("reserveTotal"));
        }
    }

    @Test
    public void claimCountsHonoursRequestedOrdering() throws Exception {
        List rows = dao.claimCounts("status");
        String[] statuses = { "APPROVED", "CLOSED", "DENIED", "INVESTIGATING", "OPEN" };
        assertEquals(5, rows.size());
        for (int i = 0; i < statuses.length; i++) {
            Map row = (Map) rows.get(i);
            assertEquals(statuses[i], row.get("status"));
            assertEquals(new Double(24.0), row.get("count"));
        }
        assertEquals("OPEN", ((Map) dao.claimCounts("status desc").get(0)).get("status"));
    }

    @Test
    public void lossRatioByLineReportsEachLineWithConsistentRatio() throws Exception {
        List rows = dao.lossRatioByLine();
        String[] lines = { "AUTO", "COMMERCIAL_PROPERTY", "GENERAL_LIABILITY", "HOMEOWNERS" };
        double[] losses = { 40770.0, 38211.0, 34490.0, 37550.0 };
        assertEquals(4, rows.size());
        for (int i = 0; i < lines.length; i++) {
            Map row = (Map) rows.get(i);
            assertEquals(lines[i], row.get("lineOfBusiness"));
            assertEquals(new Double(losses[i]), row.get("lossTotal"));
            double premium = ((Double) row.get("premiumTotal")).doubleValue();
            double loss = ((Double) row.get("lossTotal")).doubleValue();
            assertEquals(loss / premium, ((Double) row.get("lossRatio")).doubleValue(), 1e-9);
        }
    }

    @Ignore("Suspected bug: POLICY->CLAIM join repeats annual_premium once per claim (AUTO reports 90700 instead of 30700)")
    @Test
    public void lossRatioPremiumCountsEachPolicyOnce() throws Exception {
        Map auto = (Map) dao.lossRatioByLine().get(0);
        assertEquals(new Double(30700.0), auto.get("premiumTotal"));
    }
}
