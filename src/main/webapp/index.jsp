<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Home · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main id="main" tabindex="-1">
    <section class="home-hero shell" aria-labelledby="home-title">
        <div class="hero-layout">
            <div class="hero-copy">
                <p class="eyebrow">The community cookbook</p>
                <h1 id="home-title">Good recipes are worth sharing</h1>
                <p class="lede">Cook from recipes shared by other home cooks, then add a favorite from your own kitchen.</p>
                <div class="actions">
                    <% if (uiSignedIn) { %>
                        <a class="button button-primary" href="<%= uiPath %>/user/dashboard.jsp">Go to dashboard</a>
                    <% } else { %>
                        <a class="button button-primary" href="<%= uiPath %>/register.jsp">Create account</a>
                    <% } %>
                    <a class="button button-subtle" href="<%= uiPath %>/recipes.jsp">Explore recipes <span aria-hidden="true">→</span></a>
                </div>
            </div>
            <figure class="hero-picture">
                <img src="<%= uiPath %>/assets/salad.jpg" alt="A bowl of vegetables with tomatoes, avocado, chickpeas, and greens"
                    width="1400" height="933" fetchpriority="high">
                <figcaption>Photograph by <a href="https://unsplash.com/photos/bowl-of-vegetable-salads-IGfIGP5ONV0">Anna Pelzer</a></figcaption>
            </figure>
        </div>
    </section>
    <section class="home-guide shell" aria-labelledby="guide-title">
        <h2 id="guide-title">Around the table</h2>
        <div class="guide-grid">
            <article class="guide-item"><h3>Share a recipe</h3><p>Write down the ingredients and steps so someone else can make it.</p></article>
            <article class="guide-item"><h3>Rate and review</h3><p>Leave a rating or a cooking note for the next person.</p></article>
            <article class="guide-item"><h3>Find something to cook</h3><p>Browse approved recipes or search for something you have in mind.</p></article>
        </div>
    </section>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
