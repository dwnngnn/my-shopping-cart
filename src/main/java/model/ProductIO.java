package model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.ServletContext;

public final class ProductIO {

    private static final String PRODUCTS_RESOURCE = "/WEB-INF/products.txt";

    private ProductIO() {
    }

    public static List<Product> getProducts(ServletContext sc) throws IOException {
        String productPath = sc.getRealPath("WEB-INF/products.txt");
        if (productPath != null) {
            return getProducts(productPath);
        }
        try (InputStream input = sc.getResourceAsStream(PRODUCTS_RESOURCE)) {
            if (input == null) {
                throw new IOException("The product file path is unavailable.");
            }
            return getProducts(input);
        }
    }

    public static List<Product> getProducts(String productPath) throws IOException {
        try (InputStream input = Files.newInputStream(Paths.get(productPath))) {
            return getProducts(input);
        }
    }

    public static List<Product> getProducts(InputStream inputStream) throws IOException {
        List<Product> products = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] fields = line.split("\\|", 3);
                if (fields.length != 3) {
                    throw new IOException("Invalid product record on line " + lineNumber + ".");
                }

                String code = fields[0].trim();
                String description = fields[1].trim();
                double price;
                try {
                    price = Double.parseDouble(fields[2].trim());
                } catch (NumberFormatException e) {
                    throw new IOException("Invalid product price on line " + lineNumber + ".", e);
                }
                products.add(new Product(description, price, code));
            }
        }
        return products;
    }

    public static Product getProduct(String productCode, ServletContext sc) throws IOException {
        if (productCode == null || productCode.trim().isEmpty()) {
            return null;
        }
        return findProductByCode(productCode, getProducts(sc));
    }

    public static Product getProduct(String productCode, String productPath) throws IOException {
        if (productCode == null || productCode.trim().isEmpty()) {
            return null;
        }
        return findProductByCode(productCode, getProducts(productPath));
    }

    private static Product findProductByCode(String productCode, List<Product> products) {
        for (Product product : products) {
            if (productCode.equals(product.getCode())) {
                return product;
            }
        }
        return null;
    }
}
