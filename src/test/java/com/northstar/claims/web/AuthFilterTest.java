package com.northstar.claims.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import javax.servlet.FilterChain;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.Test;

public class AuthFilterTest {

    private final AuthFilter filter = new AuthFilter();
    private final boolean[] chained = new boolean[1];
    private final String[] redirect = new String[1];

    @Test
    public void anonymousProtectedActionIsRedirected() throws Exception {
        run("/claims/workbench/view.do", "/workbench/view.do", null);
        assertFalse(chained[0]);
        assertEquals("/claims/login.do", redirect[0]);
    }

    @Test
    public void pathParameterSuffixDoesNotBypassLogin() throws Exception {
        String[] suffixes = {";x.css", ";x.gif", ";x.jpg", ";a=index.jsp",
                ";a=login.do"};
        for (String suffix : suffixes) {
            run("/claims/workbench/assign.do" + suffix,
                    "/workbench/assign.do", null);
            assertFalse(suffix, chained[0]);
            assertEquals(suffix, "/claims/login.do", redirect[0]);
        }
    }

    @Test
    public void protectedActionNamedLikeLoginIsNotPublic() throws Exception {
        run("/claims/admin/login.do", "/admin/login.do", null);
        assertFalse(chained[0]);
    }

    @Test
    public void loginPageIsPublic() throws Exception {
        run("/claims/login.do", "/login.do", null);
        assertTrue(chained[0]);
        run("/claims/login.do;jsessionid=abc", "/login.do", null);
        assertTrue(chained[0]);
    }

    @Test
    public void authenticatedOperatorIsAllowed() throws Exception {
        run("/claims/workbench/view.do", "/workbench/view.do", "supervisor");
        assertTrue(chained[0]);
    }

    private void run(final String requestUri, final String servletPath,
            final String user) throws Exception {
        chained[0] = false;
        redirect[0] = null;
        final HttpSession session = proxy(HttpSession.class,
                new InvocationHandler() {
                    public Object invoke(Object p, Method m, Object[] a) {
                        return "getAttribute".equals(m.getName())
                                && "user".equals(a[0]) ? user : null;
                    }
                });
        HttpServletRequest request = proxy(HttpServletRequest.class,
                new InvocationHandler() {
                    public Object invoke(Object p, Method m, Object[] a) {
                        String name = m.getName();
                        if ("getRequestURI".equals(name)) {
                            return requestUri;
                        }
                        if ("getServletPath".equals(name)) {
                            return servletPath;
                        }
                        if ("getContextPath".equals(name)) {
                            return "/claims";
                        }
                        if ("getSession".equals(name)) {
                            return session;
                        }
                        return null;
                    }
                });
        HttpServletResponse response = proxy(HttpServletResponse.class,
                new InvocationHandler() {
                    public Object invoke(Object p, Method m, Object[] a) {
                        if ("sendRedirect".equals(m.getName())) {
                            redirect[0] = (String) a[0];
                        }
                        return null;
                    }
                });
        filter.doFilter(request, response, new FilterChain() {
            public void doFilter(ServletRequest req, ServletResponse res) {
                chained[0] = true;
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(AuthFilterTest.class.getClassLoader(),
                new Class<?>[] {type}, handler);
    }
}
