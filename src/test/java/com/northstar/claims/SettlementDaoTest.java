package com.northstar.claims;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.sql.SQLException;
import java.util.List;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.dao.SettlementDAO;
import com.northstar.claims.model.Settlement;

/** Exercises settlement persistence used by the settlement screens. */
public class SettlementDaoTest {

    private final SettlementDAO dao = new SettlementDAO();

    @Before
    public void seed() throws Exception {
        TestDatabase.reset();
    }

    @AfterClass
    public static void releaseConnections() throws Exception {
        ConnectionPool.getInstance().closeAll();
    }

    private Settlement settlement(int settlementId, int claimId) {
        Settlement value = new Settlement();
        value.setSettlementId(settlementId);
        value.setClaimId(claimId);
        value.setCoveredAmount(20000);
        value.setDeductibleApplied(500);
        value.setDepreciation(100);
        value.setCappedAtLimit(true);
        value.setSettlementAmount(10000);
        value.setCalculatedBy("adjuster2");
        value.setCalculatedDate("2019-04-01");
        return value;
    }

    @Test
    public void findByIdMapsEveryColumn() throws Exception {
        Settlement value = dao.findById(3);
        assertEquals(3, value.getSettlementId());
        assertEquals(3, value.getClaimId());
        assertEquals(1003.0, value.getCoveredAmount(), 0.0);
        assertEquals(500.0, value.getDeductibleApplied(), 0.0);
        assertEquals(100.0, value.getDepreciation(), 0.0);
        assertFalse(value.isCappedAtLimit());
        assertEquals(1003.0, value.getSettlementAmount(), 0.0);
        assertEquals("adjuster1", value.getCalculatedBy());
        assertEquals("2019-03-01", value.getCalculatedDate());
    }

    @Test
    public void findByIdReturnsNullForUnknownSettlement() throws Exception {
        assertNull(dao.findById(99999));
    }

    @Test
    public void findAllReturnsEverySettlementInIdOrder() throws Exception {
        List rows = dao.findAll();
        assertEquals(120, rows.size());
        assertEquals(dao.count(), rows.size());
        assertEquals(1, ((Settlement) rows.get(0)).getSettlementId());
        assertEquals(120, ((Settlement) rows.get(119)).getSettlementId());
    }

    @Test
    public void findByClaimReturnsNullWhenClaimHasNoSettlement() throws Exception {
        assertNull(dao.findByClaim(99999));
    }

    @Test
    public void savePersistsEveryColumn() throws Exception {
        dao.save(settlement(5000, 7));
        Settlement stored = dao.findById(5000);
        assertEquals(7, stored.getClaimId());
        assertEquals(20000.0, stored.getCoveredAmount(), 0.0);
        assertEquals(500.0, stored.getDeductibleApplied(), 0.0);
        assertEquals(100.0, stored.getDepreciation(), 0.0);
        assertTrue(stored.isCappedAtLimit());
        assertEquals(10000.0, stored.getSettlementAmount(), 0.0);
        assertEquals("adjuster2", stored.getCalculatedBy());
        assertEquals("2019-04-01", stored.getCalculatedDate());
        assertEquals(121, dao.count());
    }

    @Test
    public void findByClaimReturnsLatestSettlement() throws Exception {
        assertEquals(7, dao.findByClaim(7).getSettlementId());
        dao.save(settlement(5001, 7));
        assertEquals(5001, dao.findByClaim(7).getSettlementId());
        assertTrue(dao.findByClaim(7).isCappedAtLimit());
    }

    @Test
    public void saveRejectsDuplicateSettlementId() throws Exception {
        try {
            dao.save(settlement(3, 7));
            fail("Expected duplicate primary key to be rejected");
        } catch (SQLException expected) {
            assertEquals(3, dao.findById(3).getClaimId());
        }
    }

    @Test
    public void saveRejectsSettlementForUnknownClaim() throws Exception {
        try {
            dao.save(settlement(5002, 99999));
            fail("Expected the claim foreign key to be enforced");
        } catch (SQLException expected) {
            assertNull(dao.findById(5002));
        }
    }

    @Test
    public void deleteRemovesSettlementWithoutPayments() throws Exception {
        dao.delete(61);
        assertNull(dao.findById(61));
        assertNull(dao.findByClaim(61));
        assertEquals(119, dao.count());
    }

    @Test
    public void deleteIsRejectedWhilePaymentsReferenceTheSettlement() throws Exception {
        try {
            dao.delete(1);
            fail("Expected the payment foreign key to block deletion");
        } catch (SQLException expected) {
            assertNotNull(dao.findById(1));
        }
    }
}
