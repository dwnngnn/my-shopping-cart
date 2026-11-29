<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Register - Music Store</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/style/main.css">
</head>
<body>
    <header>
        <h1><a class="site-name" href="${pageContext.request.contextPath}/loadProducts">Music</a></h1>
        <h2 class="page-heading">Register</h2>
    </header>
    <main>
        <section class="register-form">
            <p>Enter your email address to register and view your downloads.</p>
            <c:if test="${not empty error}">
                <p class="form-error"><c:out value="${error}" /></p>
            </c:if>
            <form action="${pageContext.request.contextPath}/download" method="post" accept-charset="UTF-8">
                <label for="fullName">Full name</label>
                <input type="text" id="fullName" name="fullName"
                       value="<c:out value="${param.fullName}" />" required>
                <label for="email">Email</label>
                <input type="email" id="email" name="email"
                       value="<c:out value="${param.email}" />" required>
                <input type="submit" value="Register">
            </form>
        </section>
    </main>
    <footer>
        <p>&copy; 2026 Music. All rights reserved.</p>
    </footer>
</body>
</html>
