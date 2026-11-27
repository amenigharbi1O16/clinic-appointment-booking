<%@ page contentType="text/html; charset=UTF-8"
         pageEncoding="UTF-8" %>

<!DOCTYPE html>
<html lang="fr">

<head>
    <meta charset="UTF-8">
    <title>Accès interdit</title>
</head>

<body>

<h1>403</h1>

<p>
    Vous n'êtes pas autorisé à accéder à cette ressource.
</p>

<a href="${pageContext.request.contextPath}/login">
    Retour à la connexion
</a>

</body>

</html>
