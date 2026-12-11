package com.northstar.claims.web;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Protects claim screens with the session marker established by LoginAction.
 */
public class AuthFilter implements Filter {

    private static final Log log = LogFactory.getLog(AuthFilter.class);

    private static final Set<String> PUBLIC_PATHS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("/login.do")));

    public void init(FilterConfig config) throws ServletException {
        log.info("Claims authentication filter initialized");
    }

    public void destroy() {
        log.info("Claims authentication filter destroyed");
    }

    public void doFilter(ServletRequest request, ServletResponse response,
            FilterChain chain) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String pathInfo = httpRequest.getPathInfo();
        String path = httpRequest.getServletPath()
                + (pathInfo == null ? "" : pathInfo);
        HttpSession session = httpRequest.getSession();
        if (PUBLIC_PATHS.contains(path)
                || session.getAttribute("user") != null) {
            chain.doFilter(request, response);
            return;
        }
        log.debug("Redirecting unauthenticated request for "
                + httpRequest.getRequestURI());
        httpResponse.sendRedirect(httpRequest.getContextPath() + "/login.do");
    }
}
