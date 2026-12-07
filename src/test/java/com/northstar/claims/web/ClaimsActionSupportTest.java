package com.northstar.claims.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import com.northstar.claims.dao.ConnectionPool;
import com.northstar.claims.model.Claim;
import com.northstar.claims.model.Policy;
import com.northstar.claims.util.DatabaseBootstrap;

/** Verifies the shared parsing, normalization, and JDBC helpers used by screen actions. */
public class ClaimsActionSupportTest {

    private final ClaimsActionSupport support = new ClaimsActionSupport() { };

    private final Map requestAttributes = new HashMap();
    private final Map sessionAttributes = new HashMap();
    private final Map parameters = new HashMap();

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

    /** Builds a request whose attributes, parameters, and session live in the test maps. */
    private HttpServletRequest request() {
        final HttpSession session = (HttpSession) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class[] { HttpSession.class },
                new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if (method.getName().equals("getAttribute")) {
                            return sessionAttributes.get(args[0]);
                        }
                        if (method.getName().equals("setAttribute")) {
                            sessionAttributes.put(args[0], args[1]);
                        }
                        return null;
                    }
                });
        return (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class[] { HttpServletRequest.class },
                new InvocationHandler() {
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if (name.equals("getSession")) {
                            return session;
                        }
                        if (name.equals("getParameter")) {
                            return parameters.get(args[0]);
                        }
                        if (name.equals("getAttribute")) {
                            return requestAttributes.get(args[0]);
                        }
                        if (name.equals("setAttribute")) {
                            requestAttributes.put(args[0], args[1]);
                        }
                        return null;
                    }
                });
    }

    @Test
    public void integerAndDecimalFallBackOnUnparseableInput() {
        assertEquals(42, support.integer("42", 7));
        assertEquals(7, support.integer("4x2", 7));
        assertEquals(7, support.integer(null, 7));
        assertEquals(12.5, support.decimal("12.5", 1.0), 0.0);
        assertEquals(1.0, support.decimal("twelve", 1.0), 0.0);
        assertEquals(1.0, support.decimal(null, 1.0), 0.0);
    }

    @Test
    public void normalizedDateConvertsBrowserDatesAndDefaultsBadInput() {
        assertEquals("2019-03-15", support.normalizedDate("03/15/2019"));
        assertEquals("2020-01-01", support.normalizedDate("13/01/2019"));
        assertEquals("2019-04-01", support.normalizedDate(null));
        assertEquals("2019-04-01", support.normalizedDate(""));
        assertEquals("2019-04-01", support.normalizedDate("not a date"));
    }

    @Test
    public void validDateShapeRequiresTwoTwoFourDigits() {
        assertTrue(support.validDateShape("03/15/2019"));
        assertFalse(support.validDateShape("3/15/2019"));
        assertFalse(support.validDateShape("2019-03-15"));
        assertFalse(support.validDateShape(null));
    }

    @Test
    public void textHelpersTrimAndDefault() {
        assertTrue(support.hasText(" a "));
        assertFalse(support.hasText("   "));
        assertFalse(support.hasText(null));
        assertEquals("value", support.defaultText("  value  ", "fallback"));
        assertEquals("fallback", support.defaultText("  ", "fallback"));
        assertEquals("fallback", support.defaultText(null, "fallback"));
    }

    @Test
    public void quoteWrapsValuesAndStripsEmbeddedQuotes() {
        assertEquals("null", support.quote(null));
        assertEquals("'O Brien'", support.quote("O'Brien"));
        assertEquals("''", support.quote(""));
    }

    @Test
    public void moneyAlwaysUsesTwoDecimalsWithUsSeparator() {
        assertEquals("1234.50", support.money(1234.5));
        assertEquals("0.00", support.money(0));
        assertEquals("-3.13", support.money(-3.125));
    }

    @Test
    public void normalizersUppercaseOrApplyWorkflowDefaults() {
        assertEquals("OPEN", support.normalizeStatus(null));
        assertEquals("OPEN", support.normalizeStatus("  "));
        assertEquals("APPROVED", support.normalizeStatus(" approved "));
        assertEquals("CHECK", support.normalizeMethod(""));
        assertEquals("EFT", support.normalizeMethod(" eft"));
        assertEquals("WATER", support.normalizeLossType(null));
        assertEquals("FIRE", support.normalizeLossType("fire "));
    }

    @Test
    public void statusGroupsIgnoreCase() {
        assertTrue(support.approvedStatus("approved"));
        assertTrue(support.approvedStatus("CLOSED"));
        assertFalse(support.approvedStatus("OPEN"));
        assertFalse(support.approvedStatus(null));
        assertTrue(support.openStatus("open"));
        assertTrue(support.openStatus("Investigating"));
        assertFalse(support.openStatus("DENIED"));
        assertFalse(support.openStatus(null));
    }

    @Test
    public void financialAmountAcceptsZeroUpToOneHundredMillionExclusive() {
        assertTrue(support.financialAmount(0.0));
        assertTrue(support.financialAmount(99999999.99));
        assertFalse(support.financialAmount(-0.01));
        assertFalse(support.financialAmount(100000000.0));
    }

    @Test
    public void listHelpersHandleNullAndEmpty() {
        assertTrue(support.safeList(null).isEmpty());
        List values = new ArrayList(Arrays.asList(new Object[] { "a", "b" }));
        assertTrue(support.safeList(values) == values);
        assertEquals("a", support.firstValue(values, "none"));
        assertEquals("none", support.firstValue(new ArrayList(), "none"));
        assertEquals("none", support.firstValue(null, "none"));
        assertTrue(support.emptyList().isEmpty());
    }

    @Test
    public void labelsDescribeClaimsAndPoliciesOrUnknown() {
        Claim claim = new Claim();
        claim.setClaimNumber("CLM-00001");
        claim.setClaimantName("Claimant 1");
        assertEquals("CLM-00001 - Claimant 1", support.claimLabel(claim));
        assertEquals("Unknown claim", support.claimLabel(null));
        Policy policy = new Policy();
        policy.setPolicyNumber("NS-00001");
        policy.setLineOfBusiness("AUTO");
        assertEquals("NS-00001 - AUTO", support.policyLabel(policy));
        assertEquals("Unknown policy", support.policyLabel(null));
    }

    @Test
    public void fixedOperatorAndReportDates() {
        assertEquals("2019-04-01", support.operatorDate());
        assertEquals("2019-04-01", support.reportDate());
    }

    @Test
    public void putClaimSummaryCopiesClaimFieldsToRequest() {
        Claim claim = new Claim();
        claim.setClaimId(7);
        claim.setStatus("INVESTIGATING");
        claim.setReserveAmount(1007);
        claim.setAssignedAdjuster("adjuster2");
        claim.setLossDate("2019-01-15");
        claim.setReportedDate("2019-01-20");
        support.putClaimSummary(request(), claim);
        assertEquals(new Integer(7), requestAttributes.get("claimId"));
        assertEquals("INVESTIGATING", requestAttributes.get("claimStatus"));
        assertEquals(new Double(1007), requestAttributes.get("reserveAmount"));
        assertEquals("adjuster2", requestAttributes.get("assignedAdjuster"));
        assertEquals("2019-01-15", requestAttributes.get("lossDate"));
        assertEquals("2019-01-20", requestAttributes.get("reportedDate"));
    }

    @Test
    public void putClaimSummaryMarksMissingClaimUnknown() {
        support.putClaimSummary(request(), null);
        assertEquals("UNKNOWN", requestAttributes.get("claimStatus"));
        assertEquals(new Double(0), requestAttributes.get("reserveAmount"));
        assertFalse(requestAttributes.containsKey("claimId"));
    }

    @Test
    public void sessionAndParameterHelpers() {
        HttpServletRequest request = request();
        assertEquals("unknown", support.currentOperator(request));
        sessionAttributes.put("user", "adjuster3");
        assertEquals("adjuster3", support.currentOperator(request));

        parameters.put("claimId", "  12 ");
        assertEquals("12", support.safeParameter(request, "claimId"));
        assertEquals("", support.safeParameter(request, "missing"));

        support.rememberScreen(request, "workbench");
        assertEquals("workbench", sessionAttributes.get("lastScreen"));
        assertEquals("workbench", requestAttributes.get("screenName"));
    }

    @Test
    public void jdbcLookupsReadSeededRows() throws Exception {
        assertEquals(120, support.countRows("CLAIM"));
        assertEquals(121, support.nextId("CLAIM"));
        assertEquals("CLM-00007", support.selectString(
                "select claim_number from CLAIM where claim_id = ?", 7));
        assertEquals(1001.0, support.selectAmount(
                "select reserve_amount from CLAIM where claim_id = ?", 1), 0.0);
        List adjusters = support.selectStrings(
                "select username from ADJUSTER order by adjuster_id");
        assertEquals(6, adjusters.size());
        assertEquals("adjuster1", adjusters.get(0));
        assertEquals("supervisor", adjusters.get(5));
        assertEquals("Claimant 1", support.findClaim(1).getClaimantName());
        assertNull(support.findClaim(-1));
    }

    @Test
    public void jdbcLookupsReturnDefaultsForMissingRowsOrBadSql() {
        assertEquals("", support.selectString(
                "select claim_number from CLAIM where claim_id = ?", 99999));
        assertEquals("", support.selectString("select nothing from NOWHERE where x = ?", 1));
        assertEquals(0.0, support.selectAmount(
                "select reserve_amount from CLAIM where claim_id = ?", 99999), 0.0);
        assertEquals(0.0, support.selectAmount("select bad from NOWHERE where x = ?", 1), 0.0);
        assertTrue(support.selectStrings("select bad from NOWHERE").isEmpty());
        assertEquals(0, support.countRows("NOWHERE"));
    }

    @Test
    public void updateReturnsAffectedRowCount() throws Exception {
        assertEquals(1, support.update(
                "update ADJUSTER set region = 'NORTH' where adjuster_id = 1"));
        assertEquals(0, support.update(
                "update ADJUSTER set region = 'NORTH' where adjuster_id = 999"));
    }
}
