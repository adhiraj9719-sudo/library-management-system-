package com.library.web;

/** Page layout and escaping. Every value that reaches HTML goes through {@link #esc}. */
public final class Html {

    private static final String CSS = """
            *{box-sizing:border-box}
            body{margin:0;font:16px/1.5 system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:#f3f5f8;color:#1b2a3a}
            header{background:#1f3a5f;color:#fff}
            header .bar{max-width:1000px;margin:0 auto;padding:.7rem 1rem;display:flex;flex-wrap:wrap;gap:.5rem 1rem;align-items:center}
            header a{color:#fff;text-decoration:none;padding:.35rem .2rem}
            header .brand{font-weight:700;font-size:1.15rem;margin-right:auto}
            header form{margin:0}
            main{max-width:1000px;margin:0 auto;padding:1.25rem 1rem 3rem}
            h1{font-size:clamp(1.4rem,1.1rem + 1.3vw,1.9rem);margin:.2rem 0 1rem;color:#1f3a5f}
            h2{font-size:1.2rem;color:#1f3a5f;margin:1.6rem 0 .6rem}
            .panel{background:#fff;border:1px solid #d5dde8;border-radius:10px;padding:1rem;margin-bottom:1rem}
            .stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,140px),1fr));gap:.8rem}
            .stat{background:#fff;border:1px solid #d5dde8;border-radius:10px;padding:.8rem 1rem}
            .stat b{display:block;font-size:1.7rem;color:#2f74c0}
            .table-wrap{overflow-x:auto}
            table{width:100%;border-collapse:collapse;background:#fff}
            th{background:#1f3a5f;color:#fff;text-align:left;padding:.55rem .7rem}
            td{padding:.55rem .7rem;border-bottom:1px solid #e1e7ef;vertical-align:top}
            label{display:block;font-weight:600;margin:.7rem 0 .2rem}
            input,select{font:inherit;padding:.5rem .6rem;border:1px solid #b9c5d4;border-radius:6px;width:100%;max-width:26rem}
            .row{display:flex;flex-wrap:wrap;gap:.6rem;align-items:end}
            .row input,.row select{width:auto;min-width:10rem}
            button,.btn{font:inherit;background:#2f74c0;color:#fff;border:0;border-radius:6px;padding:.5rem 1rem;cursor:pointer;min-height:2.5rem}
            button.link{background:none;color:#fff;padding:.35rem .2rem;min-height:0}
            button.small{padding:.3rem .7rem;min-height:2rem}
            .flash{padding:.7rem 1rem;border-radius:8px;margin-bottom:1rem}
            .flash.ok{background:#e4f4ea;border:1px solid #2e8b57}
            .flash.err{background:#fbe9e7;border:1px solid #c0392b}
            .hint{color:#5a6b7d;font-size:.9rem}
            @media(max-width:640px){th,td{padding:.45rem .5rem}.row input,.row select,.row button{width:100%}}
            """;

    private Html() {
    }

    public static String esc(Object value) {
        String s = String.valueOf(value);
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String hiddenToken(String csrf) {
        return "<input type=\"hidden\" name=\"_csrf\" value=\"" + esc(csrf) + "\">";
    }

    public static String page(String title, SessionUser user, String csrf, Flash flash, String body) {
        StringBuilder nav = new StringBuilder("<a href=\"/catalog\">Catalogue</a>");
        if (user != null) {
            if (user.isLibrarian()) {
                nav.append("<a href=\"/librarian\">Dashboard</a>");
            } else {
                nav.append("<a href=\"/member\">My books</a>");
            }
            nav.append("<a href=\"/account/password\">Account</a>")
               .append("<form method=\"post\" action=\"/logout\">").append(hiddenToken(csrf))
               .append("<button class=\"link\" type=\"submit\">Sign out (").append(esc(user.name())).append(")</button></form>");
        } else {
            nav.append("<a href=\"/login\">Sign in</a><a href=\"/register\">Register</a>");
        }
        String flashHtml = flash == null ? "" : "<div class=\"flash " + (flash.error() ? "err" : "ok")
                + "\" role=\"" + (flash.error() ? "alert" : "status") + "\">" + esc(flash.message()) + "</div>";
        return "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + esc(title) + " · Library</title><style>" + CSS + "</style></head><body>"
                + "<header><div class=\"bar\"><a class=\"brand\" href=\"/\">Library</a>" + nav + "</div></header>"
                + "<main>" + flashHtml + body + "</main></body></html>";
    }

    /** A one-time message shown on the next page. */
    public record Flash(String message, boolean error) {
    }
}
