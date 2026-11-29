
package controller;

import model.Product;
import model.ProductIO;
import java.io.IOException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@WebServlet("/loadProducts")
public class ProductsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {
        String productPath = getServletContext().getRealPath("WEB-INF/products.txt");
        if (productPath == null) {
            throw new ServletException("The product file path is unavailable.");
        }

        List<Product> products = ProductIO.getProducts(productPath);
        getServletContext().setAttribute("products", products);
        HttpSession session = request.getSession();
        session.setAttribute("products", products);
        if (session.getAttribute("fullName") == null) {
            String fullName = DownloadServlet.getFullNameCookieValue(request.getCookies());
            if (fullName != null) {
                session.setAttribute("fullName", fullName);
            }
        }

        request.getRequestDispatcher("/index.jsp")
               .forward(request, response);
    }
}
