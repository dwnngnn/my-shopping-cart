package controller;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.Set;
import java.util.regex.Pattern;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import model.Product;
import model.ProductIO;

@WebServlet("/download")
public class DownloadServlet extends HttpServlet {

    private static final int THREE_YEARS_IN_SECONDS = 3 * 365 * 24 * 60 * 60;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PRODUCT_CODE_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]+$");

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        registerUser(request, response);
    }

    private void registerUser(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        if (fullName == null || fullName.trim().isEmpty()) {
            request.setAttribute("error", "Please enter your full name.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            request.setAttribute("error", "Please enter a valid email address.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        fullName = normalizeUtf8(fullName.trim());
        String encodedFullName = URLEncoder.encode(fullName, "UTF-8");
        Cookie fullNameCookie = new Cookie("fullName", encodedFullName);
        fullNameCookie.setMaxAge(THREE_YEARS_IN_SECONDS);
        fullNameCookie.setPath(cookiePath(request));
        response.addCookie(fullNameCookie);

        Cookie oldFirstNameCookie = new Cookie("firstName", "");
        oldFirstNameCookie.setMaxAge(0);
        oldFirstNameCookie.setPath(cookiePath(request));
        response.addCookie(oldFirstNameCookie);

        Cookie emailCookie = new Cookie("userEmail", email.trim());
        emailCookie.setMaxAge(THREE_YEARS_IN_SECONDS);
        emailCookie.setPath(cookiePath(request));
        response.addCookie(emailCookie);

        HttpSession session = request.getSession(false);
        if (session != null) {
            session.setAttribute("fullName", fullName.trim());
        }
        Product product = session == null ? null : (Product) session.getAttribute("product");
        String downloadUrl = request.getContextPath() + "/downloads";
        if (product != null) {
            downloadUrl += "?productCode=" + URLEncoder.encode(product.getCode(), "UTF-8");
        }
        response.sendRedirect(downloadUrl);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        checkUser(request, response);
    }

    private void checkUser(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        ServletContext sc = getServletContext();
        String productCode = request.getParameter("productCode");
        Product product = ProductIO.getProduct(productCode, sc);
        if (product == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Product not found.");
            return;
        }

        HttpSession session = request.getSession();
        session.setAttribute("product", product);
        if (!hasUserEmail(request.getCookies())) {
            response.sendRedirect(request.getContextPath() + "/register");
            return;
        }

        if ("1".equals(request.getParameter("download"))) {
            serveProductFile(request, response, product);
            return;
        }

        response.sendRedirect(downloadUrl(request, product));
    }

    private void serveProductFile(HttpServletRequest request,
                                  HttpServletResponse response,
                                  Product product) throws IOException {
        if (!PRODUCT_CODE_PATTERN.matcher(product.getCode()).matches()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid product code.");
            return;
        }

        ServletContext sc = getServletContext();
        String fallbackFileName = product.getCode() + ".mp3";

        String musicDirPath = sc.getRealPath("/WEB-INF/music");
        if (musicDirPath != null) {
            Path musicDir = Paths.get(musicDirPath).normalize();
            Path file = resolveMusicFile(musicDir, product);
            if (file != null) {
                streamAudio(response, fallbackFileName, file.getFileName().toString(),
                        Files.size(file), Files.newInputStream(file));
                return;
            }
        }

        String resourcePath = resolveMusicResourcePath(sc, product);
        if (resourcePath != null) {
            URL resourceUrl = sc.getResource(resourcePath);
            if (resourceUrl != null) {
                URLConnection connection = resourceUrl.openConnection();
                String actualFileName = resourcePath.substring(resourcePath.lastIndexOf('/') + 1);
                streamAudio(response, fallbackFileName, actualFileName,
                        connection.getContentLengthLong(), connection.getInputStream());
                return;
            }
        }

        response.sendError(HttpServletResponse.SC_NOT_FOUND,
                "Music file was not found: " + product.getCode() + ".mp3");
    }

    private void streamAudio(HttpServletResponse response,
                             String fallbackFileName,
                             String actualFileName,
                             long contentLength,
                             InputStream inputStream) throws IOException {
        response.setContentType("audio/mpeg");
        response.setHeader("Content-Disposition",
                buildContentDisposition(fallbackFileName, actualFileName));
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        if (contentLength >= 0) {
            response.setContentLengthLong(contentLength);
        }

        try (InputStream input = inputStream;
             OutputStream output = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            output.flush();
        }
    }

    private Path resolveMusicFile(Path musicDir, Product product) throws IOException {
        if (!Files.isDirectory(musicDir)) {
            return null;
        }
        String[] candidateBaseNames = {product.getCode(), product.getDescription()};
        for (String baseName : candidateBaseNames) {
            if (!isSafeBaseName(baseName)) {
                continue;
            }
            String expectedFileName = baseName.trim() + ".mp3";
            Path candidate = musicDir.resolve(expectedFileName).normalize();
            if (candidate.startsWith(musicDir) && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }

        for (String baseName : candidateBaseNames) {
            if (!isSafeBaseName(baseName)) {
                continue;
            }
            String expectedNfc = normalizeNfc(baseName.trim() + ".mp3");
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(musicDir, "*.mp3")) {
                for (Path entry : stream) {
                    if (Files.isRegularFile(entry)
                            && expectedNfc.equals(normalizeNfc(entry.getFileName().toString()))) {
                        return entry;
                    }
                }
            }
        }
        return null;
    }

    private String resolveMusicResourcePath(ServletContext sc, Product product) {
        Set<String> resourcePaths = sc.getResourcePaths("/WEB-INF/music");
        if (resourcePaths == null || resourcePaths.isEmpty()) {
            return null;
        }
        String[] candidateBaseNames = {product.getCode(), product.getDescription()};
        for (String baseName : candidateBaseNames) {
            if (!isSafeBaseName(baseName)) {
                continue;
            }
            String expectedNfc = normalizeNfc(baseName.trim() + ".mp3");
            for (String resourcePath : resourcePaths) {
                int slashIndex = resourcePath.lastIndexOf('/');
                String fileName = slashIndex >= 0 ? resourcePath.substring(slashIndex + 1) : resourcePath;
                if (expectedNfc.equals(normalizeNfc(fileName))) {
                    return resourcePath;
                }
            }
        }
        return null;
    }

    private static boolean isSafeBaseName(String baseName) {
        if (baseName == null) {
            return false;
        }
        String trimmed = baseName.trim();
        return !trimmed.isEmpty() && !trimmed.contains("/") && !trimmed.contains("\\")
                && !trimmed.contains("..");
    }

    private static String normalizeNfc(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC);
    }

    private String buildContentDisposition(String fallbackFileName, String actualFileName)
            throws IOException {
        String encodedFileName = URLEncoder.encode(actualFileName, "UTF-8").replace("+", "%20");
        return "attachment; filename=\"" + fallbackFileName + "\"; filename*=UTF-8''"
                + encodedFileName;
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

    static String getFullNameCookieValue(Cookie[] cookies) throws IOException {
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if ("fullName".equals(cookie.getName()) && !cookie.getValue().isEmpty()) {
                return normalizeUtf8(URLDecoder.decode(cookie.getValue(), "UTF-8"));
            }
        }
        return null;
    }

    private static String normalizeUtf8(String value) {
        if (value == null || value.indexOf('\uFFFD') >= 0) {
            return value;
        }

        try {
            byte[] latin1Bytes = value.getBytes(StandardCharsets.ISO_8859_1);
            String repaired = new String(latin1Bytes, StandardCharsets.UTF_8);
            if (repaired.indexOf('\uFFFD') < 0
                    && repaired.matches(".*[^\\x00-\\x7F].*")
                    && repaired.length() <= value.length()) {
                return repaired;
            }
        } catch (IllegalArgumentException ignored) {
            // Keep the original value if it is not a recoverable encoding artifact.
        }
        return value;
    }

    private String downloadUrl(HttpServletRequest request, Product product) throws IOException {
        String productCode = URLEncoder.encode(product.getCode(), "UTF-8");
        return request.getContextPath() + "/downloads?productCode=" + productCode;
    }

    private String cookiePath(HttpServletRequest request) {
        String contextPath = request.getContextPath();
        return contextPath.isEmpty() ? "/" : contextPath + "/";
    }
}
