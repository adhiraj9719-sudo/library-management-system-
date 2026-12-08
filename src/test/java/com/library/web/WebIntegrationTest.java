package com.library.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.AppContext;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.support.TestApp;
import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Drives the servlets over real HTTP against a real embedded Tomcat, the way a browser would. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WebIntegrationTest {

    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private AppContext app;
    private WebServer server;
    private String base;

    /** One browser: its own cookie jar, never following redirects so each step can be inspected. */
    private final class Browser {
        final CookieManager cookies = new CookieManager();
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).followRedirects(HttpClient.Redirect.NEVER).build();

        HttpResponse<String> get(String path) throws IOException, InterruptedException {
            return http.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> post(String path, Map<String, String> form) throws IOException, InterruptedException {
            String body = form.entrySet().stream()
                    .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));
            return http.send(HttpRequest.newBuilder(URI.create(base + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        }

        /** Loads a page and returns the CSRF token its forms carry. */
        String token(String path) throws IOException, InterruptedException {
            Matcher m = CSRF.matcher(get(path).body());
            assertTrue(m.find(), "no CSRF token on " + path);
            return m.group(1);
        }

        HttpResponse<String> login(String email, String password) throws IOException, InterruptedException {
            String token = token("/login");
            return post("/login", Map.of("_csrf", token, "email", email, "password", password));
        }

        String sessionId() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(c -> c.getName().equals("JSESSIONID")).map(HttpCookie::getValue).findFirst().orElse("");
        }
    }

    @BeforeAll
    void startServer() throws LibraryException {
        app = TestApp.create();
        server = new WebServer(app);
        server.start(0);
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterAll
    void stopServer() {
        server.stop();
    }

    private String uniqueEmail() {
        return "u" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private String location(HttpResponse<?> r) {
        return r.headers().firstValue("Location").orElse("");
    }

    private Browser signedInMember() throws Exception {
        String email = uniqueEmail();
        app.auth.registerMember("Web Member", email, TestApp.STRONG);
        Browser b = new Browser();
        assertEquals(302, b.login(email, TestApp.STRONG).statusCode());
        return b;
    }

    private Browser signedInLibrarian() throws Exception {
        Browser b = new Browser();
        assertEquals(302, b.login(TestApp.ADMIN_EMAIL, TestApp.ADMIN_PASSWORD).statusCode());
        return b;
    }

    // ---- public pages and headers ------------------------------------------------------------

    @Test
    void theRootRedirectsAnonymousVisitorsToTheCatalogue() throws Exception {
        HttpResponse<String> r = new Browser().get("/");
        assertEquals(302, r.statusCode());
        assertTrue(location(r).endsWith("/catalog"), location(r));
    }

    @Test
    void everyResponseCarriesSecurityHeaders() throws Exception {
        HttpResponse<String> r = new Browser().get("/catalog");
        assertEquals(200, r.statusCode());
        assertEquals("nosniff", r.headers().firstValue("X-Content-Type-Options").orElse(""));
        assertEquals("DENY", r.headers().firstValue("X-Frame-Options").orElse(""));
        assertTrue(r.headers().firstValue("Content-Security-Policy").orElse("").contains("frame-ancestors 'none'"));
        assertTrue(r.headers().firstValue("Content-Type").orElse("").contains("charset=UTF-8"));
        assertTrue(r.body().contains("name=\"viewport\""), "pages must be mobile friendly");
    }

    @Test
    void sessionCookieIsHttpOnlyAndSameSite() throws Exception {
        HttpResponse<String> r = new Browser().get("/login");
        String setCookie = r.headers().allValues("Set-Cookie").stream().filter(c -> c.startsWith("JSESSIONID")).findFirst().orElse("");
        assertTrue(setCookie.toLowerCase().contains("httponly"), setCookie);
        assertTrue(setCookie.toLowerCase().contains("samesite=lax"), setCookie);
    }

    @Test
    void catalogueEscapesHtmlInBookTitles() throws Exception {
        Book b = app.library.addBook("<script>alert(1)</script>", "A <b>bold</b> author", "XSS", 1);
        String body = new Browser().get("/catalog?q=alert").body();
        assertTrue(body.contains("&lt;script&gt;alert(1)&lt;/script&gt;"), body);
        assertFalse(body.contains("<script>alert(1)"));
        assertFalse(body.contains("<b>bold</b>"));
        app.library.deleteBook(b.id());
    }

    @Test
    void catalogueSearchAndPagingWork() throws Exception {
        for (int i = 0; i < 12; i++) {
            app.library.addBook("Pagetest " + String.format("%02d", i), "Pager", "Paging", 1);
        }
        Browser b = new Browser();
        String first = b.get("/catalog?q=Pagetest&field=title").body();
        assertTrue(first.contains("12 book(s) found"));
        assertTrue(first.contains("Page 1 of 2"));
        assertTrue(first.contains("Pagetest 00") && !first.contains("Pagetest 11"));
        assertTrue(b.get("/catalog?q=Pagetest&page=2").body().contains("Pagetest 11"));
        assertTrue(b.get("/catalog?q=Pager&field=author").body().contains("12 book(s) found"));
    }

    @Test
    void jsonApiReturnsMatchingBooks() throws Exception {
        app.library.addBook("Json \"Quoted\" Book", "API Author", "Api", 2);
        HttpResponse<String> r = new Browser().get("/api/books?q=Quoted");
        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(r.body().contains("\"count\":1"), r.body());
        assertTrue(r.body().contains("Json \\\"Quoted\\\" Book"), r.body());
    }

    @Test
    void healthReportsUp() throws Exception {
        HttpResponse<String> r = new Browser().get("/health");
        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"status\":\"UP\""), r.body());
    }

    @Test
    void unknownUrlsGetA404() throws Exception {
        assertEquals(404, new Browser().get("/no-such-page").statusCode());
    }

    // ---- access control ------------------------------------------------------------------

    @Test
    void protectedPagesSendAnonymousVisitorsToSignIn() throws Exception {
        Browser b = new Browser();
        for (String path : new String[] {"/member", "/librarian", "/librarian/report.csv", "/account/password"}) {
            HttpResponse<String> r = b.get(path);
            assertEquals(302, r.statusCode(), path);
            assertTrue(location(r).endsWith("/login"), path + " -> " + location(r));
        }
    }

    @Test
    void rolesAreSeparated() throws Exception {
        assertEquals(403, signedInMember().get("/librarian").statusCode());
        assertEquals(403, signedInMember().get("/librarian/report.csv").statusCode());
        assertEquals(403, signedInLibrarian().get("/member").statusCode());
        assertEquals(200, signedInMember().get("/member").statusCode());
        assertEquals(200, signedInLibrarian().get("/librarian").statusCode());
    }

    // ---- sign-in -------------------------------------------------------------------------

    @Test
    void postsWithoutAValidCsrfTokenAreRefused() throws Exception {
        Browser b = new Browser();
        assertEquals(403, b.post("/login", Map.of("email", TestApp.ADMIN_EMAIL, "password", TestApp.ADMIN_PASSWORD)).statusCode());
        b.get("/login");
        assertEquals(403, b.post("/login", Map.of("_csrf", "forged", "email", TestApp.ADMIN_EMAIL, "password", TestApp.ADMIN_PASSWORD)).statusCode());
    }

    @Test
    void signingInStartsANewSessionAndSignOutEndsIt() throws Exception {
        String email = uniqueEmail();
        app.auth.registerMember("Session Tester", email, TestApp.STRONG);
        Browser b = new Browser();
        b.get("/login");
        String before = b.sessionId();
        assertFalse(before.isEmpty());
        HttpResponse<String> in = b.post("/login", Map.of("_csrf", b.token("/login"), "email", email, "password", TestApp.STRONG));
        assertEquals(302, in.statusCode());
        assertNotEquals(before, b.sessionId(), "session id must change at sign-in (session fixation)");
        String page = b.get("/member").body();
        assertTrue(page.contains("My books"));

        assertEquals(405, b.get("/logout").statusCode(), "signing out must not be possible with a plain link");
        HttpResponse<String> out = b.post("/logout", Map.of("_csrf", b.token("/member")));
        assertEquals(302, out.statusCode());
        assertTrue(location(b.get("/member")).endsWith("/login"));
    }

    @Test
    void wrongPasswordsShowOneMessageThenLockTheAccount() throws Exception {
        String email = uniqueEmail();
        app.auth.registerMember("Lock Tester", email, TestApp.STRONG);
        Browser b = new Browser();
        assertEquals(302, b.login(email, "wrong-1").statusCode());
        assertTrue(b.get("/login").body().contains("Invalid email or password."));
        b.login(email, "wrong-2");
        b.get("/login");
        b.login(email, "wrong-3");
        assertTrue(b.get("/login").body().contains("Too many failed sign-in attempts"));
        b.login(email, TestApp.STRONG);                      // the right password is refused while locked
        assertTrue(b.get("/login").body().contains("Too many failed sign-in attempts"));
        assertTrue(location(b.get("/member")).endsWith("/login"));
    }

    // ---- registration and passwords ---------------------------------------------------------

    @Test
    void registrationRejectsWeakPasswordsAndAcceptsStrongOnes() throws Exception {
        Browser b = new Browser();
        String email = uniqueEmail();
        HttpResponse<String> weak = b.post("/register", Map.of("_csrf", b.token("/register"), "name", "New Person",
                "email", email, "password", "password123", "confirm", "password123"));
        assertEquals(400, weak.statusCode());
        assertTrue(weak.body().contains("too common"), weak.body());
        assertTrue(weak.body().contains(email), "the form keeps what was typed");

        HttpResponse<String> ok = b.post("/register", Map.of("_csrf", b.token("/register"), "name", "New Person",
                "email", email, "password", TestApp.STRONG, "confirm", TestApp.STRONG));
        assertEquals(302, ok.statusCode());
        assertEquals(302, b.login(email, TestApp.STRONG).statusCode());
        assertTrue(b.get("/member").body().contains("My books"));
    }

    @Test
    void passwordChangeWorksEndToEndForALibrarian() throws Exception {
        String email = uniqueEmail();
        app.auth.createLibrarian("Temp Librarian", email, TestApp.STRONG);
        Browser b = new Browser();
        assertEquals(302, b.login(email, TestApp.STRONG).statusCode());
        String token = b.token("/account/password");

        b.post("/account/password", Map.of("_csrf", token, "current", "nope", "password", "Cedar-Falcon-482", "confirm", "Cedar-Falcon-482"));
        assertTrue(b.get("/account/password").body().contains("current password is not correct"));
        b.post("/account/password", Map.of("_csrf", token, "current", TestApp.STRONG, "password", "welcome12345", "confirm", "welcome12345"));
        assertTrue(b.get("/account/password").body().contains("too common"));
        b.post("/account/password", Map.of("_csrf", token, "current", TestApp.STRONG, "password", "Cedar-Falcon-482", "confirm", "Cedar-Falcon-482"));
        assertTrue(b.get("/account/password").body().contains("Password changed."));

        Browser fresh = new Browser();
        assertEquals(302, fresh.login(email, "Cedar-Falcon-482").statusCode());
        assertTrue(fresh.get("/librarian").statusCode() == 200);
    }

    // ---- borrowing, returning, reports ---------------------------------------------------------

    @Test
    void aMemberCanBorrowAndReturnThroughTheWebPortal() throws Exception {
        Book book = app.library.addBook("Web Borrow Test", "Tester", "Testing", 1);
        Browser b = signedInMember();
        String token = b.token("/catalog");

        assertEquals(302, b.post("/member/borrow", Map.of("_csrf", token, "bookId", String.valueOf(book.id()))).statusCode());
        String mine = b.get("/member").body();
        assertTrue(mine.contains("Borrowed &#39;Web Borrow Test&#39;") || mine.contains("Web Borrow Test"), mine);
        assertTrue(mine.contains("On loan"));
        assertEquals(0, app.books.findById(book.id()).orElseThrow().availableCopies());

        Matcher loanId = Pattern.compile("name=\"loanId\" value=\"(\\d+)\"").matcher(mine);
        assertTrue(loanId.find());
        assertEquals(302, b.post("/member/return", Map.of("_csrf", token, "loanId", loanId.group(1))).statusCode());
        assertTrue(b.get("/member").body().contains("Returned"));
        assertEquals(1, app.books.findById(book.id()).orElseThrow().availableCopies());
    }

    @Test
    void aSecondMemberCannotBorrowTheLastCopyOrReturnSomeoneElsesLoan() throws Exception {
        Book book = app.library.addBook("Only Copy", "Tester", "Testing", 1);
        Browser first = signedInMember();
        Browser second = signedInMember();
        first.post("/member/borrow", Map.of("_csrf", first.token("/catalog"), "bookId", String.valueOf(book.id())));

        second.post("/member/borrow", Map.of("_csrf", second.token("/catalog"), "bookId", String.valueOf(book.id())));
        assertTrue(second.get("/member").body().contains("No copies"));

        Matcher loanId = Pattern.compile("name=\"loanId\" value=\"(\\d+)\"").matcher(first.get("/member").body());
        assertTrue(loanId.find());
        second.post("/member/return", Map.of("_csrf", second.token("/member"), "loanId", loanId.group(1)));
        assertTrue(second.get("/member").body().contains("not yours"));
    }

    @Test
    void borrowRequiresTheMemberRole() throws Exception {
        Book book = app.library.addBook("Staff Test", "Tester", "Testing", 1);
        Browser librarian = signedInLibrarian();
        assertEquals(403, librarian.post("/member/borrow", Map.of("_csrf", librarian.token("/librarian"),
                "bookId", String.valueOf(book.id()))).statusCode());
        assertEquals(302, new Browser().post("/member/borrow", Map.of("bookId", "1")).statusCode());
    }

    @Test
    void theLibrarianCanDownloadTheInventoryAsCsv() throws Exception {
        app.library.addBook("=CMD()", "CSV Author", "Csv", 1);
        HttpResponse<String> r = signedInLibrarian().get("/librarian/report.csv");
        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        assertTrue(r.headers().firstValue("Content-Disposition").orElse("").startsWith("attachment; filename=\"inventory-"));
        assertTrue(r.body().startsWith("\"ID\",\"Title\""));
        assertTrue(r.body().contains("\"'=CMD()\""), "formula cells must be defused");
    }

    @Test
    void theDashboardShowsStatsAndRunsTheDueDateCheck() throws Exception {
        Browser b = signedInLibrarian();
        String page = b.get("/librarian").body();
        assertTrue(page.contains("Active loans") && page.contains("Titles per genre"));
        assertEquals(302, b.post("/librarian", Map.of("_csrf", b.token("/librarian"))).statusCode());
        assertTrue(b.get("/librarian").body().contains("reminder(s) created."));
        assertEquals(403, b.post("/librarian", Map.of()).statusCode(), "no CSRF token");
    }
}
