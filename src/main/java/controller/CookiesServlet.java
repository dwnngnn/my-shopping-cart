
package controller;

import java.io.IOException;
import java.net.URLDecoder;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/cookies")
public class CookiesServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if ("delete".equals(request.getParameter("action"))) {
            String contextPath = request.getContextPath();
            String contextCookiePath = contextPath.isEmpty() ? "/" : contextPath;
            String nestedCookiePath = contextPath.isEmpty() ? "/" : contextPath + "/";

            String[] names = {"userEmail", "fullName", "firstName", "emailCookie"};

            for (String name : names) {
                expireCookie(response, name, contextCookiePath);
                expireCookie(response, name, nestedCookiePath);
            }

            response.sendRedirect(contextPath + "/cookies");
            return;
        }

        Cookie[] cookies = request.getCookies();

        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("fullName".equals(cookie.getName())) {
                    cookie.setValue(URLDecoder.decode(cookie.getValue(), "UTF-8"));
                }
            }
        }

        request.getRequestDispatcher("/view_cookies.jsp").forward(request, response);
    }

    private void expireCookie(HttpServletResponse response, String name, String path) {
        Cookie cookie = new Cookie(name, "");
        cookie.setMaxAge(0);
        cookie.setPath(path);
        response.addCookie(cookie);
    }
}
