package com.library.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HtmlTest {

    @Test
    void escapesEveryCharacterThatCanBreakOutOfHtml() {
        assertEquals("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;", Html.esc("<script>alert('x')</script>"));
        assertEquals("a &amp; b &quot;c&quot;", Html.esc("a & b \"c\""));
        assertEquals("42", Html.esc(42));
    }

    @Test
    void pagesEscapeTheUserNameAndShowRoleSpecificLinks() {
        SessionUser evil = new SessionUser(1, "<img src=x onerror=alert(1)>", "e@example.com", "MEMBER");
        String page = Html.page("Title <b>", evil, "tok\"en", new Html.Flash("<i>hi</i>", true), "<p>body</p>");
        assertFalse(page.contains("<img src=x"));
        assertFalse(page.contains("<i>hi</i>"));
        assertTrue(page.contains("&lt;img src=x onerror=alert(1)&gt;"));
        assertTrue(page.contains("href=\"/member\""));
        assertFalse(page.contains("href=\"/librarian\""));
        assertTrue(page.contains("value=\"tok&quot;en\""));
        assertTrue(page.contains("name=\"viewport\""));
    }

    @Test
    void anonymousVisitorsGetSignInLinks() {
        String page = Html.page("Home", null, "t", null, "");
        assertTrue(page.contains("href=\"/login\"") && page.contains("href=\"/register\""));
        assertFalse(page.contains("Sign out"));
    }
}
