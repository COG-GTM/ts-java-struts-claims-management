package com.northstar.claims.web;

import com.northstar.claims.dao.PaymentDAO;
import com.northstar.claims.dao.SettlementDAO;
import com.northstar.claims.model.Payment;
import com.northstar.claims.model.Settlement;
import java.util.Arrays;
import java.util.List;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionMapping;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Handles the PaymentIssueAction request in the claims web module.
 * The action loads screen data and completes the configured request workflow.
 */
public class PaymentIssueAction extends ClaimsActionSupport {

    private static final List PAYMENT_METHODS = Arrays.asList(
            new String[] { "CHECK" });

    private static final Object ISSUE_LOCK = new Object();

    public ActionForward execute(ActionMapping mapping, ActionForm form,
            HttpServletRequest request, HttpServletResponse response)
            throws Exception {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            response.setHeader("Allow", "POST");
            response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return mapping.findForward("error");
        }
        int claimId = integer(request.getParameter("claimId"), 119);
        if (!authorizeClaim(request, response, findClaim(claimId))) {
            return mapping.findForward("denied");
        }
        String payeeName = request.getParameter("payeeName");
        String method = request.getParameter("paymentMethod");
        double amount = Math.round(
                decimal(request.getParameter("amount"), -1) * 100) / 100.0;
        Payment payment = new Payment();
        synchronized (ISSUE_LOCK) {
            Settlement settlement = new SettlementDAO().findByClaim(claimId);
            if (settlement == null || !hasText(payeeName)
                    || payeeName.trim().length() > 100 || method == null
                    || !PAYMENT_METHODS.contains(method.trim().toUpperCase())
                    || !financialAmount(amount) || amount <= 0.0
                    || Math.round(amount * 100) > Math.round(
                            (settlement.getSettlementAmount()
                                    - new PaymentDAO().totalIssued(claimId))
                                    * 100)) {
                log.warn("Rejected payment request for claim " + claimId
                        + " by operator " + currentOperator(request));
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("message", "errors.payment.invalid");
                return mapping.findForward("error");
            }
            int paymentId = nextId("PAYMENT");
            payment.setPaymentId(paymentId);
            payment.setClaimId(claimId);
            payment.setSettlementId(settlement.getSettlementId());
            payment.setPayeeName(payeeName.trim());
            payment.setAmount(amount);
            payment.setPaymentMethod(method.trim().toUpperCase());
            payment.setCheckNumber("CHK-" + paymentId);
            payment.setIssuedDate("2019-04-03");
            payment.setStatus("ISSUED");
            new PaymentDAO().insert(payment);
        }
        request.setAttribute("paymentId", new Integer(payment.getPaymentId()));
        request.setAttribute("claimId", new Integer(claimId));
        request.setAttribute("paymentAmount", new Double(payment.getAmount()));
        request.setAttribute("checkNumber", payment.getCheckNumber());
        request.setAttribute("paymentStatus", payment.getStatus());
        request.setAttribute("screenName", "detail");
        return mapping.findForward("payment");
    }
}
