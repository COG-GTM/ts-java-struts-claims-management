package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.sql.SQLException;
import java.util.List;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import com.northstar.claims.dao.ClaimDAO;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.model.Claim;

/** Exercises the claim workbench JDBC gateway against the seeded database. */
public class ClaimDaoTest {

    private final ClaimDAO dao = new ClaimDAO();

    @Before
    public void seed() throws Exception {
        TestDatabase.reset();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    @Test
    public void findByIdMapsEveryColumn() throws Exception {
        Claim claim = dao.findById(2);
        assertEquals(2, claim.getClaimId());
        assertEquals("CLM-00002", claim.getClaimNumber());
        assertEquals(2, claim.getPolicyId());
        assertEquals("Claimant 2", claim.getClaimantName());
        assertEquals("2019-01-15", claim.getLossDate());
        assertEquals("2019-02-15", claim.getReportedDate());
        assertEquals("WATER", claim.getLossType());
        assertEquals("Seeded claim 2", claim.getDescription());
        assertEquals("INVESTIGATING", claim.getStatus());
        assertEquals(1002.0, claim.getReserveAmount(), 0.0);
        assertEquals("adjuster2", claim.getAssignedAdjuster());
        assertEquals("supervisor", claim.getCreatedBy());
        assertEquals("2019-02-15", claim.getCreatedDate());
    }

    @Test
    public void findByIdReturnsNullForUnknownClaim() throws Exception {
        assertNull(dao.findById(99999));
    }

    @Test
    public void findAllReturnsEveryClaimInIdOrder() throws Exception {
        List claims = dao.findAll();
        assertEquals(120, claims.size());
        assertEquals(dao.count(), claims.size());
        for (int i = 0; i < claims.size(); i++) {
            assertEquals(i + 1, ((Claim) claims.get(i)).getClaimId());
        }
    }

    @Test
    public void findByStatusReturnsOnlyMatchingClaimsInIdOrder() throws Exception {
        List claims = dao.findByStatus("OPEN");
        assertEquals(24, claims.size());
        int previous = 0;
        for (int i = 0; i < claims.size(); i++) {
            Claim claim = (Claim) claims.get(i);
            assertEquals("OPEN", claim.getStatus());
            assertTrue(claim.getClaimId() > previous);
            previous = claim.getClaimId();
        }
    }

    @Test
    public void findByStatusReturnsEmptyListForUnknownStatus() throws Exception {
        assertTrue(dao.findByStatus("REOPENED").isEmpty());
    }

    @Test
    public void searchMatchesDescriptionFragmentWithoutStatusFilter() throws Exception {
        List claims = dao.search("claim 11", null);
        assertEquals(11, claims.size());
        assertEquals(claims.size(), dao.search("claim 11", "").size());
        for (int i = 0; i < claims.size(); i++) {
            assertTrue(((Claim) claims.get(i)).getDescription().indexOf("claim 11") >= 0);
        }
    }

    @Test
    public void searchAppliesStatusFilterWhenSupplied() throws Exception {
        List claims = dao.search("claim 11", "OPEN");
        assertEquals(2, claims.size());
        for (int i = 0; i < claims.size(); i++) {
            assertEquals("OPEN", ((Claim) claims.get(i)).getStatus());
        }
    }

    @Test
    public void searchReturnsEmptyListWhenNothingMatches() throws Exception {
        assertTrue(dao.search("no such description", null).isEmpty());
    }

    @Test
    public void assignChangesOnlyTheAssignedAdjuster() throws Exception {
        dao.assign(1, "adjuster3");
        Claim claim = dao.findById(1);
        assertEquals("adjuster3", claim.getAssignedAdjuster());
        assertEquals("OPEN", claim.getStatus());
        assertEquals("adjuster2", dao.findById(2).getAssignedAdjuster());
    }

    @Test
    public void updateStatusMovesClaimBetweenStatusQueues() throws Exception {
        dao.updateStatus(1, "CLOSED");
        assertEquals("CLOSED", dao.findById(1).getStatus());
        assertEquals(23, dao.findByStatus("OPEN").size());
        assertEquals(25, dao.findByStatus("CLOSED").size());
    }

    @Test
    public void updateReserveStoresNewAmount() throws Exception {
        dao.updateReserve(3, 2500.75);
        Claim claim = dao.findById(3);
        assertEquals(2500.75, claim.getReserveAmount(), 0.0);
        assertEquals("APPROVED", claim.getStatus());
    }

    @Test
    public void updatesToUnknownClaimAreIgnored() throws Exception {
        dao.updateStatus(99999, "CLOSED");
        dao.updateReserve(99999, 1.0);
        assertNull(dao.findById(99999));
        assertEquals(120, dao.count());
    }

    @Test
    public void deleteIsRejectedWhileDependentRecordsExist() throws Exception {
        try {
            dao.delete(1);
            fail("Expected the foreign keys from notes and payments to block deletion");
        } catch (SQLException expected) {
            assertNotNull(dao.findById(1));
        }
        assertEquals(120, dao.count());
    }

    @Test
    public void deleteOfUnknownClaimIsANoOp() throws Exception {
        dao.delete(99999);
        assertEquals(120, dao.count());
    }
}
