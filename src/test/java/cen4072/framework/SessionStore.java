package cen4072.framework;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.Cookie;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.json.Json;

/**
 * Saves and restores GitHub login cookies so the tests can reuse one logged-in
 * session instead of doing a full password + 2FA login in every browser.
 *
 * The cookie file is a login token. It lives in .auth/ (gitignored) and must
 * never be committed or shared.
 */
public final class SessionStore {

    private static final Json JSON = new Json();

    private SessionStore() {
    }

    public static List<Map<String, Object>> capture(WebDriver driver) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Cookie c : driver.manage().getCookies()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", c.getName());
            m.put("value", c.getValue());
            m.put("domain", c.getDomain());
            m.put("path", c.getPath());
            m.put("secure", c.isSecure());
            m.put("httpOnly", c.isHttpOnly());
            if (c.getSameSite() != null) {
                m.put("sameSite", c.getSameSite());
            }
            if (c.getExpiry() != null) {
                m.put("expiry", c.getExpiry().getTime() / 1000L);
            }
            list.add(m);
        }
        return list;
    }

    public static void save(List<Map<String, Object>> cookies, Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, JSON.toJson(cookies), StandardCharsets.UTF_8);
    }

    public static List<Map<String, Object>> read(Path file) throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        String text = Files.readString(file, StandardCharsets.UTF_8);
        return JSON.toType(text, Json.LIST_OF_MAPS_TYPE);
    }

    /**
     * Adds the saved cookies to the browser and reloads. Returns true when GitHub
     * then shows a signed-in user.
     */
    public static boolean apply(WebDriver driver, List<Map<String, Object>> cookies) {
        driver.get(Config.BASE_URL + "/");
        driver.manage().deleteAllCookies();
        for (Map<String, Object> m : cookies) {
            try {
                driver.manage().addCookie(toCookie(m));
            } catch (RuntimeException ignored) {
                // A cookie for another subdomain cannot be set from github.com; it is not needed.
            }
        }
        driver.navigate().refresh();
        return GitHubAuth.isLoggedIn(driver);
    }

    private static Cookie toCookie(Map<String, Object> m) {
        String name = String.valueOf(m.get("name"));
        Cookie.Builder b = new Cookie.Builder(name, String.valueOf(m.get("value")));
        Object path = m.get("path");
        b.path(path == null ? "/" : path.toString());
        // __Host- cookies are not allowed to carry a Domain attribute.
        Object domain = m.get("domain");
        if (domain != null && !name.startsWith("__Host-")) {
            b.domain(domain.toString());
        }
        b.isSecure(Boolean.TRUE.equals(m.get("secure")));
        b.isHttpOnly(Boolean.TRUE.equals(m.get("httpOnly")));
        if (m.get("sameSite") != null) {
            b.sameSite(m.get("sameSite").toString());
        }
        if (m.get("expiry") instanceof Number) {
            b.expiresOn(new Date(((Number) m.get("expiry")).longValue() * 1000L));
        }
        return b.build();
    }
}
