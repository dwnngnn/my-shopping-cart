package controller;

import java.io.IOException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import model.Product;
import model.ProductIO;

@WebServlet("/downloads")
public class DownloadsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Cookie[] cookies = request.getCookies();
        if (!hasUserEmail(cookies)) {
            response.sendRedirect(request.getContextPath() + "/register");
            return;
        }

        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("fullName") == null) {
            String fullName = DownloadServlet.getFullNameCookieValue(cookies);
            if (fullName != null) {
                session.setAttribute("fullName", fullName);
            }
        }
        Product selectedProduct = session == null
                ? null : (Product) session.getAttribute("product");
        String productCode = request.getParameter("productCode");
        if (productCode != null) {
            if (selectedProduct == null || !productCode.equals(selectedProduct.getCode())) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Product selection not found.");
                return;
            }
            request.setAttribute("selectedProduct", selectedProduct);
        }
        request.setAttribute("products", getOrLoadProducts(request));
        request.getRequestDispatcher("/downloads.jsp").forward(request, response);
    }

    @SuppressWarnings("unchecked")
    private List<Product> getOrLoadProducts(HttpServletRequest request) throws IOException {
        HttpSession session = request.getSession();
        List<Product> products = (List<Product>) session.getAttribute("products");
        if (products == null) {
            products = (List<Product>) getServletContext().getAttribute("products");
        }
        if (products == null) {
            String productPath = getServletContext().getRealPath("WEB-INF/products.txt");
            if (productPath != null) {
                products = ProductIO.getProducts(productPath);
                getServletContext().setAttribute("products", products);
            }
        }
        if (products != null && session.getAttribute("products") == null) {
            session.setAttribute("products", products);
        }
        return products;
    }

    private boolean hasUserEmail(Cookie[] cookies) {
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            if ("userEmail".equals(cookie.getName()) && !cookie.getValue().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
